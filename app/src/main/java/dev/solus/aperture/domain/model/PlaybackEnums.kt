package dev.solus.aperture.domain.model

enum class AspectRatioMode(
    val label: String,
    val ratioString: String?,
) {
    BEST_FIT("Best Fit", null),
    FIT_SCREEN("Fit Screen", null),
    FILL("Fill", null),
    CENTER("Center", null),
    RATIO_16_9("16:9", "16:9"),
    RATIO_16_10("16:10", "16:10"),
    RATIO_4_3("4:3", "4:3"),
    RATIO_21_9("21:9", "21:9"),
    RATIO_235_1("2.35:1", "235:100"),
    ORIGINAL("Original", null);

    fun next(): AspectRatioMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    companion object {
        fun fromName(name: String?): AspectRatioMode =
            entries.firstOrNull { it.name == name } ?: BEST_FIT
    }
}

enum class HardwareAccelMode(
    val label: String,
    val description: String,
) {
    AUTO("Automatic", "Use hardware decoding when supported by the device"),
    FULL("Full Acceleration", "Hardware decoding and zero-copy surface rendering"),
    DECODING_ONLY("Decoding Only", "Hardware decoding with software post-processing"),
    DISABLED("Disabled (Software)", "Decode entirely on CPU for maximum codec compatibility");

    companion object {
        fun fromName(name: String?): HardwareAccelMode =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class DeinterlaceMode(
    val label: String,
    val vlcOptionValue: String?,
) {
    AUTO("Auto", null),
    OFF("Off", "off"),
    BLEND("Blend", "blend"),
    YADIF("Yadif", "yadif"),
    YADIF_2X("Yadif (2x)", "yadif2x");

    companion object {
        fun fromName(name: String?): DeinterlaceMode =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class RepeatMode(val label: String) {
    OFF("Repeat Off"),
    ONE("Repeat One"),
    ALL("Repeat All");

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        fun fromName(name: String?): RepeatMode =
            entries.firstOrNull { it.name == name } ?: OFF
    }
}

enum class SortOrder(val label: String) {
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    DATE_DESC("Newest First"),
    DATE_ASC("Oldest First"),
    DURATION_DESC("Longest First"),
    SIZE_DESC("Largest First");

    companion object {
        fun fromName(name: String?): SortOrder =
            entries.firstOrNull { it.name == name } ?: DATE_DESC
    }
}

enum class VideoViewMode(val label: String) {
    GRID("Grid"),
    LIST("List"),
    FOLDERS("Folders");

    fun next(): VideoViewMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    companion object {
        fun fromName(name: String?): VideoViewMode =
            entries.firstOrNull { it.name == name } ?: GRID
    }
}

enum class NetworkProtocol(
    val scheme: String,
    val label: String,
    val defaultPort: Int,
) {
    SMB("smb", "SMB / CIFS", 445),
    FTP("ftp", "FTP", 21),
    SFTP("sftp", "SFTP", 22),
    WEBDAV("http", "WebDAV", 80),
    HTTP("http", "HTTP", 80),
    RTSP("rtsp", "RTSP", 554);

    companion object {
        fun fromName(name: String?): NetworkProtocol =
            entries.firstOrNull { it.name == name } ?: SMB
    }
}
