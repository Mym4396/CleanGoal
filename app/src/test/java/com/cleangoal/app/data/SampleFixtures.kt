package com.cleangoal.app.data

object SampleFixtures {
    fun load(fileName: String): String {
        val stream = SampleFixtures::class.java.getResourceAsStream("/fixtures/$fileName")
            ?: error("Synthetic test fixture not found: /fixtures/$fileName")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
