package com.example.wecareto_project.data

import com.example.wecareto_project.data.local.ResourceStore
import com.example.wecareto_project.data.remote.ResourceRemoteDataSource
import com.example.wecareto_project.data.remote.TorontoResourceDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ResourceRepository(
    private val store: ResourceStore,
    private val remote: ResourceRemoteDataSource,
    private val resolveCoordinates: suspend (Resource) -> Resource = { it }
) {
    val resources = store.observeResources()
    private val refreshLock = Mutex()

    suspend fun seedReferrals() = store.upsert(ReferralResources.all())
    suspend fun getResourceById(id: String) = store.findById(id)

    suspend fun refresh(): DataResult<Int> = refreshLock.withLock {
        try {
            val downloaded = remote.fetchResources()
            require(downloaded.isNotEmpty()) { "No usable resources were returned." }
            val resources = downloaded.map { resource ->
                val saved = store.findById(resource.id)
                if (!LocationMath.valid(resource.latitude, resource.longitude) &&
                    saved != null && saved.address == resource.address &&
                    LocationMath.valid(saved.latitude, saved.longitude)) {
                    resource.copy(latitude = saved.latitude, longitude = saved.longitude)
                } else resource
            }
            // Show the listings immediately, then fill in coordinates as lookups finish.
            store.replaceSource(TorontoResourceDto.SOURCE, resources)
            for (resource in resources) {
                if (!LocationMath.valid(resource.latitude, resource.longitude)) {
                    val located = resolveCoordinates(resource)
                    if (located != resource) store.upsert(listOf(located))
                }
            }
            DataResult.Success(resources.size)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            DataResult.Failure("Couldn’t update Toronto resources. Previously saved resources are still available. Please try again.")
        }
    }
}
