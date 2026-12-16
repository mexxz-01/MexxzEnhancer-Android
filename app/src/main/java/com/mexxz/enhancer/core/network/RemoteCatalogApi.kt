package com.mexxz.enhancer.core.network

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Url

@Serializable
data class RemoteCatalogDto(
    val version: Int = 1,
    val effects: List<RemoteEffectDto> = emptyList()
)

@Serializable
data class RemoteEffectDto(
    val id: String,
    val name: String,
    val category: String = "General",
    val type: String = "lut", // "lut", "shader", "overlay"
    val assetPath: String = "",
    val thumbUrl: String = "",
    val isPro: Boolean = false,
    val sha256: String = "",
    val downloadUrl: String = "",
    val minAppVersion: Int = 1
)

@Serializable
data class EffectManifestDto(
    val id: String,
    val type: String = "lut",
    val uniforms: Map<String, Float> = emptyMap(),
    val defaults: Map<String, Float> = emptyMap()
)

interface RemoteCatalogApi {
    @GET
    suspend fun fetchCatalog(@Url catalogUrl: String): RemoteCatalogDto
}
