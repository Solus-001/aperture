package dev.solus.aperture.domain.model

/**
 * All 16 supported themes: Material You dynamic system theming plus 15 handcrafted built-in palettes.
 */
enum class ThemeId {
    MATERIAL_YOU,
    GRUVBOX_DARK,
    GRUVBOX_LIGHT,
    CATPPUCCIN_MOCHA,
    CATPPUCCIN_MACCHIATO,
    CATPPUCCIN_FRAPPE,
    CATPPUCCIN_LATTE,
    TOKYO_NIGHT,
    TOKYO_NIGHT_STORM,
    ROSE_PINE,
    ROSE_PINE_MOON,
    ROSE_PINE_DAWN,
    NORD,
    DRACULA,
    KANAGAWA_WAVE,
    EVERFOREST_DARK;

    val isLightPalette: Boolean
        get() = this == GRUVBOX_LIGHT || this == CATPPUCCIN_LATTE || this == ROSE_PINE_DAWN

    val isDarkPalette: Boolean
        get() = this != MATERIAL_YOU && !isLightPalette

    companion object {
        val builtInThemes: List<ThemeId>
            get() = entries.filter { it != MATERIAL_YOU }

        fun fromName(name: String?): ThemeId =
            entries.firstOrNull { it.name == name } ?: MATERIAL_YOU
    }
}

/**
 * Controls light/dark appearance when [ThemeId.MATERIAL_YOU] is selected.
 */
enum class DarkModeOption(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(name: String?): DarkModeOption =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}
