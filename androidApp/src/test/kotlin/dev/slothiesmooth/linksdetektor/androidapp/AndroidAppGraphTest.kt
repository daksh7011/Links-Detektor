package dev.slothiesmooth.linksdetektor.androidapp

import dev.slothiesmooth.linksdetektor.client.DefaultFeatureOrder
import dev.slothiesmooth.linksdetektor.feature.detektor.api.DetektorRoute
import dev.zacsweers.metro.createGraph
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidAppGraphTest {
    @Test
    fun `the android graph builds with the detektor feature`() {
        val graph = createGraph<AndroidAppGraph>()
        assertEquals(DefaultFeatureOrder, graph.featureOrder)
        assertEquals(DetektorRoute, graph.appStartRoute.route)
        assertEquals(1, graph.features.size)
    }
}
