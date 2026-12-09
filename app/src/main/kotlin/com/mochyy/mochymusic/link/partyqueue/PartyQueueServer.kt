// PartyQueueServer.kt

package com.mochyy.mochymusic.link.partyqueue

import android.content.Context
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import com.mochyy.mochymusic.di.ApplicationScope
import com.mochyy.mochymusic.extensions.metadata
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.link.LinkHttpServer
import com.mochyy.mochymusic.link.LinkPlayer
import com.mochyy.mochymusic.link.LinkRequest
import com.mochyy.mochymusic.link.LinkResponse
import com.mochyy.mochymusic.link.LinkSongs
import com.mochyy.mochymusic.link.LinkWire
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.net.Inet4Address
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** A song in the guest queue, with how many guests backed it. */
@Immutable
data class GuestSong(val id: String, val title: String, val artist: String, val votes: Int)

/**
 * A browser queue for people who don't have Auralis installed: the host shows a QR code, guests
 * open it on any phone, search for a song and vote. The host's own player remains the one that
 * plays everything, and all of it stays on the local network behind a random token in the link.
 */
@Singleton
class PartyQueueServer @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    private val _url = MutableStateFlow<String?>(null)
    val url: StateFlow<String?> = _url.asStateFlow()

    private var server: LinkHttpServer? = null
    private var token = ""
    private val voters = ConcurrentHashMap<String, MutableSet<String>>()
    private val votes = ConcurrentHashMap<String, Int>()
    private val main = Handler(Looper.getMainLooper())

    fun start(): Boolean {
        if (_active.value) return true
        if (LinkPlayer.current() == null) return false
        token = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().take(8)
        voters.clear()
        votes.clear()
        val started = LinkHttpServer("GuestQueue", ::route).apply { start(Port) }
        server = started
        val ip = localAddress()
        _url.value = if (ip != null) "${LinkWire.baseUrl(ip, started.port)}/?t=$token" else null
        _active.value = true
        return true
    }

    fun stop() {
        server?.stop()
        server = null
        voters.clear()
        votes.clear()
        _active.value = false
        _url.value = null
    }

    private fun localAddress(): String? = runCatching {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val properties = connectivity.getLinkProperties(connectivity.activeNetwork) ?: return null
        properties.linkAddresses.map { it.address }
            .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }?.hostAddress
    }.getOrNull()

    private fun route(request: LinkRequest): LinkResponse {
        val given = request.query["t"].orEmpty()
        if (token.isBlank() || !MessageDigest.isEqual(given.toByteArray(), token.toByteArray())) {
            return LinkResponse.status(403, "bad link")
        }
        return when {
            request.path == "/" -> LinkResponse.bytes(PageHtml.toByteArray(Charsets.UTF_8), "text/html; charset=utf-8")
            request.path == "/api/state" -> LinkResponse.json(stateJson().toString())
            request.path == "/api/add" && request.method == "POST" -> add(request)
            request.path == "/api/vote" && request.method == "POST" -> vote(request)
            else -> LinkResponse.status(404)
        }
    }

    /** the player is a main-thread object, so reads from the http workers hop there and wait */
    private fun <T> onMain(block: () -> T): T? {
        var result: T? = null
        val done = CountDownLatch(1)
        main.post {
            try {
                result = block()
            } finally {
                done.countDown()
            }
        }
        if (!done.await(3, TimeUnit.SECONDS)) return null
        return result
    }

    private fun stateJson(): JSONObject = JSONObject().put("active", _active.value).apply {
        val playerState = onMain {
            val connection = LinkPlayer.current() ?: return@onMain null
            val player = connection.player
            val now = player.currentMediaItem?.metadata
            val current = player.currentMediaItemIndex
            val items = JSONArray()
            for (index in current + 1 until minOf(player.mediaItemCount, current + 21)) {
                val item = player.getMediaItemAt(index)
                val id = item.mediaId
                items.put(
                    JSONObject()
                        .put("id", id)
                        .put("title", item.metadata?.title ?: id)
                        .put("artist", item.metadata?.artists?.joinToString { it.name }.orEmpty())
                        .put("votes", votes[id] ?: 0),
                )
            }
            Triple(now?.let(LinkSongs::toJson), player.playWhenReady, items)
        }
        if (playerState == null) return@apply
        put("playing", playerState.second)
        put("queue", playerState.third)
        playerState.first?.let { put("song", it) }
    }

    private fun add(request: LinkRequest): LinkResponse {
        val body = runCatching { JSONObject(request.bodyText()) }.getOrNull()
            ?: return LinkResponse.status(400, "bad json")
        val query = body.optString("query").trim()
        if (query.isBlank() || query.length > 120) return LinkResponse.status(400, "bad query")
        scope.launch(Dispatchers.IO) {
            val song = runCatching {
                YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
                    .getOrNull()?.items?.filterIsInstance<SongItem>()?.firstOrNull()
            }.getOrNull() ?: return@launch
            onMain {
                LinkPlayer.current()?.addToQueue(listOf(song.toMediaItem()))
                Unit
            }
            votes.putIfAbsent(song.id, 0)
            Timber.tag("GuestQueue").d("added ${song.title}")
        }
        return LinkResponse.json("{}")
    }

    private fun vote(request: LinkRequest): LinkResponse {
        val body = runCatching { JSONObject(request.bodyText()) }.getOrNull()
            ?: return LinkResponse.status(400, "bad json")
        val id = body.optString("id")
        val guest = body.optString("guest")
        if (id.isBlank() || guest.isBlank()) return LinkResponse.status(400)
        val set = voters.computeIfAbsent(id) { ConcurrentHashMap.newKeySet() }
        if (body.optInt("delta", 1) >= 0 && !set.add(guest)) return LinkResponse.json("{}")
        votes[id] = (votes[id] ?: 0) + 1

        // one step toward the front per vote: the guests see the order move without the host
        // having to touch their phone
        onMain {
            val player = LinkPlayer.current()?.player ?: return@onMain null
            val from = (0 until player.mediaItemCount).firstOrNull { player.getMediaItemAt(it).mediaId == id }
            val first = player.currentMediaItemIndex + 1
            if (from != null && from > first) player.moveMediaItem(from, from - 1)
            Unit
        }
        return LinkResponse.json("{}")
    }

    private companion object {
        const val Port = 47_804
    }
}

/** Served from the host itself: no CDN, no build step, no install, no analytics. */
private val PageHtml = """
<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Guest queue</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#101013;color:#fff;font:15px system-ui,-apple-system,sans-serif}
header{padding:24px 20px 12px}h1{margin:0;font-size:22px}p.sub{margin:6px 0 0;color:#9a9a9a;font-size:13px}
main{padding:12px 20px 40px}input{width:100%;background:#25252b;border:0;border-radius:12px;color:#fff;padding:14px;font-size:16px}
button{background:#fff;color:#000;border:0;border-radius:12px;padding:12px 16px;font-weight:700;font-size:14px}
.add{display:flex;gap:8px;margin-bottom:18px}.add input{flex:1}
.now{background:#1d1d22;border-radius:14px;padding:14px;margin-bottom:14px}
h2{font-size:12px;text-transform:uppercase;color:#9a9a9a;letter-spacing:.08em;margin:18px 0 8px}
.row{display:flex;align-items:center;gap:10px;padding:12px 0;border-bottom:1px solid #232329}
.row .t{flex:1;min-width:0}.row .title{white-space:nowrap;overflow:hidden;text-overflow:ellipsis;font-weight:600}
.row .artist{color:#9a9a9a;font-size:12px}.vote{background:#31313a;color:#fff;padding:8px 12px}
.msg{color:#ff9b91;font-size:13px;min-height:18px}
</style></head><body>
<header><h1>Guest queue</h1><p class="sub">Add a song, vote for one already there.</p></header>
<main>
<div class="now" id="now">Nothing playing yet</div>
<div class="add"><input id="q" placeholder="Search for a song" autocomplete="off"><button onclick="add()">Add</button></div>
<div class="msg" id="msg"></div>
<h2>Playing soon</h2><div id="queue"></div>
</main>
<script>
var params=new URLSearchParams(location.search),token=params.get('t')||'',guest=localStorage.getItem('guest');
if(!guest){guest=Math.random().toString(36).slice(2);localStorage.setItem('guest',guest)}
function api(path,body){return fetch(path+'?t='+encodeURIComponent(token),{method:body?'POST':'GET',
 headers:body?{'Content-Type':'application/json'}:{},body:body?JSON.stringify(body):undefined})}
function esc(s){var d=document.createElement('div');d.textContent=s||'';return d.innerHTML}
function add(){var q=document.getElementById('q').value.trim();if(!q)return;
 document.getElementById('msg').textContent='Looking for it…';
 api('/api/add',{query:q,guest:guest}).then(function(r){document.getElementById('q').value='';
 document.getElementById('msg').textContent=r.ok?'Added to the queue':'Could not add that song'}).catch(function(){document.getElementById('msg').textContent='Host is offline'})}
function vote(id){api('/api/vote',{id:id,guest:guest,delta:1}).then(load)}
function load(){api('/api/state').then(function(r){return r.json()}).then(function(s){
 var now=document.getElementById('now'),song=s.song;
 now.textContent=song?(song.title+' — '+(song.artists||[]).map(function(a){return a.name}).join(', ')):'Nothing playing yet';
 var list=(s.queue||[]).slice().sort(function(a,b){return (b.votes||0)-(a.votes||0)});
 document.getElementById('queue').innerHTML=list.length?list.map(function(x){
  return '<div class="row"><div class="t"><div class="title">'+esc(x.title)+'</div><div class="artist">'+esc(x.artist)+'</div></div>'+
   '<button class="vote" onclick="vote('+JSON.stringify(x.id)+')">▲ '+(x.votes||0)+'</button></div>'}).join(''):'<p class="sub">Nothing queued yet.</p>'
}).catch(function(){document.getElementById('msg').textContent='Can’t reach the host'})}
load();setInterval(load,2000);
</script></body></html>
""".trimIndent()
