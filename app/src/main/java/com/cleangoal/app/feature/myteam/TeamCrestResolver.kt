package com.cleangoal.app.feature.myteam

import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.repository.EntityRepository
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Resolves team crest URLs at runtime from team profile data, caching successful results in memory.
 * Fetches run concurrently with a bounded semaphore and isolate individual failures.
 */
class TeamCrestResolver(
    private val fetchLogoUrl: suspend (teamId: String) -> Result<String?>,
    private val maxConcurrency: Int = DEFAULT_MAX_CONCURRENCY,
) {
    constructor(
        entityRepository: EntityRepository,
        maxConcurrency: Int = DEFAULT_MAX_CONCURRENCY,
    ) : this(
        fetchLogoUrl = { teamId -> entityRepository.getTeamProfile(teamId).map { it.logoUrl } },
        maxConcurrency = maxConcurrency,
    )

    private val memoryCache = ConcurrentHashMap<String, String>()
    private val semaphore = Semaphore(maxConcurrency.coerceAtLeast(1))

    fun cachedLogo(teamId: String): String? {
        val key = normalizeKey(teamId)
        if (key.isEmpty()) return null
        return memoryCache[key]
    }

    suspend fun resolveLogo(teamId: String): String? {
        val key = normalizeKey(teamId)
        if (key.isEmpty()) return null
        memoryCache[key]?.let { return it }
        return fetchOne(key)
    }

    /**
     * Resolves logos for [teamIds] concurrently, returning a map keyed by the requested team IDs.
     * Teams that fail or return blank URLs are omitted so callers can keep existing placeholders.
     */
    suspend fun resolveLogos(teamIds: Collection<String>): Map<String, String> {
        val distinctIds = teamIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (distinctIds.isEmpty()) return emptyMap()

        val entries = supervisorScope {
            distinctIds.map { requestedId ->
                async {
                    val key = normalizeKey(requestedId)
                    val logo = memoryCache[key] ?: fetchOne(key)
                    if (!logo.isNullOrBlank()) requestedId to logo else null
                }
            }.awaitAll().filterNotNull()
        }
        return entries.toMap()
    }

    private suspend fun fetchOne(normalizedKey: String): String? {
        memoryCache[normalizedKey]?.let { return it }
        return try {
            semaphore.withPermit {
                memoryCache[normalizedKey] ?: run {
                    val fetched = fetchLogoUrl(normalizedKey)
                        .getOrNull()
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    if (fetched != null) {
                        memoryCache.putIfAbsent(normalizedKey, fetched)
                        memoryCache[normalizedKey] ?: fetched
                    } else {
                        null
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    private fun normalizeKey(teamId: String): String = IdNormalizer.toPrefixedEntityId(teamId)

    companion object {
        const val DEFAULT_MAX_CONCURRENCY: Int = 6
    }
}
