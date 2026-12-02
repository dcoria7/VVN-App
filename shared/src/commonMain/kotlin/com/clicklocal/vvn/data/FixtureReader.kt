package com.clicklocal.vvn.data

/**
 * Read a fixture by filename, such as "fracc-capital-norte.json". The roughly 500 KB of
 * data fixtures live in Android assets or the iOS bundle. Each app supplies a reader so the
 * shared layer can stay independent of platform resource APIs. Remove this with
 * [FakeVvnDataSource] once API integration is complete.
 */
fun interface FixtureReader {
    fun read(name: String): String?
}

/** In-memory fixture reader for tests. */
class MapFixtureReader(private val entries: Map<String, String>) : FixtureReader {
    override fun read(name: String): String? = entries[name]
}
