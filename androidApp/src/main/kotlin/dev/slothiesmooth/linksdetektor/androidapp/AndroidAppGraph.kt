package dev.slothiesmooth.linksdetektor.androidapp

import dev.slothiesmooth.linksdetektor.client.BaseAppGraph
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph

@DependencyGraph(AppScope::class)
interface AndroidAppGraph : BaseAppGraph
