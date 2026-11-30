package dev.slothiesmooth.linksdetektor.client

import dev.slothiesmooth.linksdetektor.feature.detektor.api.DetektorRoute
import dev.zacsweers.metro.createGraph
import kotlin.test.Test
import kotlin.test.assertEquals

class IosAppGraphTest {
    @Test
    fun `the ios graph builds with the detektor feature`() {
        val graph = createGraph<IosAppGraph>()
        assertEquals(DefaultFeatureOrder, graph.featureOrder)
        assertEquals(DetektorRoute, graph.appStartRoute.route)
        assertEquals(1, graph.features.size)
    }
}
