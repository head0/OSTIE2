package ostie.core.map

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** D-104: a road, rail or path with `is_tunnel` true is drawn apart; without it, exactly as before. */
class TunnelStyleTest {
    private val style = JSONObject(File("../app/src/main/assets/map/style.json").readText())
    private val night = JSONObject(File("../app/src/main/assets/map/night.json").readText())
    private val layers = style.getJSONArray("layers").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
    private val roads = layers.filter { it.optString("source-layer") == "roads" && it.getString("type") == "line" }
    private val tunnel = JSONArray("""["==", ["get", "is_tunnel"], true]""")
    private val open = JSONArray().put("!").put(tunnel)

    private fun JSONArray.last() = get(length() - 1)

    private fun JSONArray.withoutLast() = JSONArray((0 until length() - 1).map { get(it) })

    @Test
    fun everyRoadEdgeHasADashedTunnelTwinRightAfterIt() {
        val casings = roads.filter { it.getString("id").endsWith("-casing") && "-tunnel-" !in it.getString("id") }
        assertEquals(5, casings.size)
        for (open in casings) {
            val id = open.getString("id")
            val twin = layers[layers.indexOf(open) + 1]
            assertEquals(id.replace("-casing", "-tunnel-casing"), twin.getString("id"))
            assertEquals(this.open.toString(), open.getJSONArray("filter").last().toString(), id)
            assertEquals(tunnel.toString(), twin.getJSONArray("filter").last().toString(), id)
            // The same roads, only the tunnel test differs.
            assertEquals(
                open.getJSONArray("filter").withoutLast().toString(),
                twin.getJSONArray("filter").withoutLast().toString(),
            )
            assertTrue(twin.getJSONObject("paint").has("line-dasharray"), id)
            assertEquals(
                open.getJSONObject("paint").get("line-width").toString(),
                twin.getJSONObject("paint").get("line-width").toString(),
            )
            assertTrue(night.has(twin.getString("id")), "night colour of ${twin.getString("id")}")
        }
    }

    @Test
    fun roadsRailsAndPathsInATunnelArePalerAndTheOthersKeepTheirOpacity() {
        val before = mapOf("rail-service" to 0.55, "paths-halo" to 0.75)
        val fills = roads.filter { !it.getString("id").endsWith("-casing") }
        assertEquals(9, fills.size)
        for (layer in fills) {
            val id = layer.getString("id")
            val opacity = layer.getJSONObject("paint").getJSONArray("line-opacity")
            assertEquals("case", opacity.getString(0), id)
            assertEquals(tunnel.toString(), opacity.getJSONArray(1).toString(), id)
            val inTunnel = opacity.getDouble(2)
            val openAir = opacity.getDouble(3)
            assertEquals(before[id] ?: 1.0, openAir, id)
            assertTrue(inTunnel < openAir, id)
        }
    }
}
