// Tile: a glanceable now-playing card for the watch face.

package music.fanom.auralis.wear

import androidx.wear.tiles.LayoutElementBuilders.Column
import androidx.wear.tiles.LayoutElementBuilders.Layout
import androidx.wear.tiles.LayoutElementBuilders.Text
import androidx.wear.tiles.ResourceBuilders.Resources
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import androidx.wear.tiles.TimelineBuilders.Timeline
import androidx.wear.tiles.TimelineBuilders.TimelineEntry
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

class NowPlayingTileService : TileService() {
    override fun onTileRequest(request: androidx.wear.tiles.RequestBuilders.TileRequest): ListenableFuture<Tile> {
        val prefs = getSharedPreferences(WearData.PrefsName, MODE_PRIVATE)
        val title = prefs.getString("title", "Auralis").orEmpty()
        val artist = prefs.getString("artist", "Open Auralis on your phone").orEmpty()
        val playing = prefs.getBoolean("playing", false)

        fun line(value: String) = Text.Builder().setText(value.ifBlank { "Auralis" }).build()

        val layout = Layout.Builder()
            .setRoot(
                Column.Builder()
                    .addContent(line(if (playing) "▶  $title" else "⏸  $title"))
                    .addContent(line(artist))
                    .build(),
            )
            .build()
        val timeline = Timeline.Builder()
            .addTimelineEntry(TimelineEntry.Builder().setLayout(layout).build())
            .build()
        return Futures.immediateFuture(
            Tile.Builder().setResourcesVersion("1").setTimeline(timeline).build(),
        )
    }

    override fun onResourcesRequest(request: androidx.wear.tiles.RequestBuilders.ResourcesRequest): ListenableFuture<Resources> =
        Futures.immediateFuture(Resources.Builder().build())
}
