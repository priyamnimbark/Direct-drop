package com.example.data

enum class UploadProvider(
    val displayName: String,
    val subtitle: String,
    val durationLabel: String,
    val ttlMillis: Long?, // null = permanent, 72h = Litterbox, 3h = Uguu
    val maxSizeBytes: Long,
    val maxFileSizeLabel: String
) {
    CATBOX(
        displayName = "Catbox",
        subtitle = "Permanent direct hosting",
        durationLabel = "Permanent",
        ttlMillis = null,
        maxSizeBytes = 200L * 1024L * 1024L,
        maxFileSizeLabel = "200 MB"
    ),
    LITTERBOX(
        displayName = "Litterbox",
        subtitle = "Temporary auto-deleting",
        durationLabel = "72 Hours",
        ttlMillis = 72L * 3600L * 1000L,
        maxSizeBytes = 1024L * 1024L * 1024L,
        maxFileSizeLabel = "1 GB"
    ),
    UGUU(
        displayName = "Uguu.se",
        subtitle = "Fast anonymous temporary host",
        durationLabel = "3 Hours",
        ttlMillis = 3L * 3600L * 1000L,
        maxSizeBytes = 128L * 1024L * 1024L,
        maxFileSizeLabel = "128 MB"
    );

    fun isExpired(timestamp: Long): Boolean {
        val ttl = ttlMillis ?: return false
        return (System.currentTimeMillis() - timestamp) > ttl
    }

    companion object {
        fun fromDisplayName(name: String): UploadProvider? {
            return values().firstOrNull { it.displayName.equals(name, ignoreCase = true) }
        }
    }
}
