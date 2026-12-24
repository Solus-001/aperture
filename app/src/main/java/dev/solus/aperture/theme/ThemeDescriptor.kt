package dev.solus.aperture.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.solus.aperture.domain.model.ThemeId

/**
 * Logical grouping for browsing and filtering built-in themes in Theme Studio.
 */
enum class ThemeFamily(val label: String) {
    SYSTEM("System"),
    GRUVBOX("Gruvbox"),
    CATPPUCCIN("Catppuccin"),
    TOKYO_NIGHT("Tokyo Night"),
    ROSE_PINE("Rosé Pine"),
    CLASSIC("Classic"),
}

/**
 * Rich visual metadata describing a selectable Aperture theme.
 */
@Immutable
data class ThemeDescriptor(
    val id: ThemeId,
    val displayName: String,
    val subtitle: String,
    val family: ThemeFamily,
    val isDark: Boolean,
    val previewBackground: Color,
    val previewSurface: Color,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewTertiary: Color,
    val previewText: Color,
)

val MaterialYouDescriptor = ThemeDescriptor(
    id = ThemeId.MATERIAL_YOU,
    displayName = "Material You",
    subtitle = "Adapts live to your wallpaper palette",
    family = ThemeFamily.SYSTEM,
    isDark = true,
    previewBackground = Color(0xFF121318),
    previewSurface = Color(0xFF1E2028),
    previewPrimary = Color(0xFFA8C7FA),
    previewSecondary = Color(0xFFC2C9D6),
    previewTertiary = Color(0xFFEFB8C8),
    previewText = Color(0xFFE3E2E9),
)

/**
 * Ordered catalog of all 15 handcrafted built-in Aperture themes.
 */
val AllBuiltInThemes: List<ThemeDescriptor> = listOf(
    ThemeDescriptor(
        id = ThemeId.GRUVBOX_DARK,
        displayName = "Gruvbox Dark",
        subtitle = "Warm retro amber & earthy charcoal",
        family = ThemeFamily.GRUVBOX,
        isDark = true,
        previewBackground = Color(0xFF282828),
        previewSurface = Color(0xFF3C3836),
        previewPrimary = Color(0xFFFE8019),
        previewSecondary = Color(0xFFFABD2F),
        previewTertiary = Color(0xFFB8BB26),
        previewText = Color(0xFFEBDBB2),
    ),
    ThemeDescriptor(
        id = ThemeId.GRUVBOX_LIGHT,
        displayName = "Gruvbox Light",
        subtitle = "Sunlit parchment & terracotta ink",
        family = ThemeFamily.GRUVBOX,
        isDark = false,
        previewBackground = Color(0xFFFBF1C7),
        previewSurface = Color(0xFFEBDBB2),
        previewPrimary = Color(0xFFAF3A03),
        previewSecondary = Color(0xFFB57614),
        previewTertiary = Color(0xFF79740E),
        previewText = Color(0xFF3C3836),
    ),
    ThemeDescriptor(
        id = ThemeId.CATPPUCCIN_MOCHA,
        displayName = "Catppuccin Mocha",
        subtitle = "Deep velvety espresso & pastel mauve",
        family = ThemeFamily.CATPPUCCIN,
        isDark = true,
        previewBackground = Color(0xFF1E1E2E),
        previewSurface = Color(0xFF313244),
        previewPrimary = Color(0xFFCBA6F7),
        previewSecondary = Color(0xFFF5C2E7),
        previewTertiary = Color(0xFFA6E3A1),
        previewText = Color(0xFFCDD6F4),
    ),
    ThemeDescriptor(
        id = ThemeId.CATPPUCCIN_MACCHIATO,
        displayName = "Catppuccin Macchiato",
        subtitle = "Soft twilight indigo & lavender",
        family = ThemeFamily.CATPPUCCIN,
        isDark = true,
        previewBackground = Color(0xFF24273A),
        previewSurface = Color(0xFF363A4F),
        previewPrimary = Color(0xFFC6A0F6),
        previewSecondary = Color(0xFF8AADF4),
        previewTertiary = Color(0xFFA6DA95),
        previewText = Color(0xFFCAD3F5),
    ),
    ThemeDescriptor(
        id = ThemeId.CATPPUCCIN_FRAPPE,
        displayName = "Catppuccin Frappé",
        subtitle = "Balanced dusk slate & muted pastels",
        family = ThemeFamily.CATPPUCCIN,
        isDark = true,
        previewBackground = Color(0xFF303446),
        previewSurface = Color(0xFF414559),
        previewPrimary = Color(0xFFCA9EE6),
        previewSecondary = Color(0xFF8CAAEE),
        previewTertiary = Color(0xFFA6D189),
        previewText = Color(0xFFC6D0F5),
    ),
    ThemeDescriptor(
        id = ThemeId.CATPPUCCIN_LATTE,
        displayName = "Catppuccin Latte",
        subtitle = "Crisp daylight studio & royal mauve",
        family = ThemeFamily.CATPPUCCIN,
        isDark = false,
        previewBackground = Color(0xFFEFF1F5),
        previewSurface = Color(0xFFDCE0E8),
        previewPrimary = Color(0xFF8839EF),
        previewSecondary = Color(0xFF1E66F5),
        previewTertiary = Color(0xFF40A02B),
        previewText = Color(0xFF4C4F69),
    ),
    ThemeDescriptor(
        id = ThemeId.TOKYO_NIGHT,
        displayName = "Tokyo Night",
        subtitle = "Neon Shibuya midnight & electric blue",
        family = ThemeFamily.TOKYO_NIGHT,
        isDark = true,
        previewBackground = Color(0xFF1A1B26),
        previewSurface = Color(0xFF24283B),
        previewPrimary = Color(0xFF7AA2F7),
        previewSecondary = Color(0xFFBB9AF7),
        previewTertiary = Color(0xFF7DCFFF),
        previewText = Color(0xFFC0CAF5),
    ),
    ThemeDescriptor(
        id = ThemeId.TOKYO_NIGHT_STORM,
        displayName = "Tokyo Night Storm",
        subtitle = "Rain-washed blue slate & vivid accents",
        family = ThemeFamily.TOKYO_NIGHT,
        isDark = true,
        previewBackground = Color(0xFF24283B),
        previewSurface = Color(0xFF292E42),
        previewPrimary = Color(0xFF7AA2F7),
        previewSecondary = Color(0xFF9ECE6A),
        previewTertiary = Color(0xFFF7768E),
        previewText = Color(0xFFC0CAF5),
    ),
    ThemeDescriptor(
        id = ThemeId.ROSE_PINE,
        displayName = "Rosé Pine",
        subtitle = "Soho midnight plum, rose gold & foam",
        family = ThemeFamily.ROSE_PINE,
        isDark = true,
        previewBackground = Color(0xFF191724),
        previewSurface = Color(0xFF26233A),
        previewPrimary = Color(0xFFEBBCBA),
        previewSecondary = Color(0xFFC4A7E7),
        previewTertiary = Color(0xFF9CCFD8),
        previewText = Color(0xFFE0DEF4),
    ),
    ThemeDescriptor(
        id = ThemeId.ROSE_PINE_MOON,
        displayName = "Rosé Pine Moon",
        subtitle = "Luminous violet night & coral rose",
        family = ThemeFamily.ROSE_PINE,
        isDark = true,
        previewBackground = Color(0xFF232136),
        previewSurface = Color(0xFF393552),
        previewPrimary = Color(0xFFEA9A97),
        previewSecondary = Color(0xFFC4A7E7),
        previewTertiary = Color(0xFF9CCFD8),
        previewText = Color(0xFFE0DEF4),
    ),
    ThemeDescriptor(
        id = ThemeId.ROSE_PINE_DAWN,
        displayName = "Rosé Pine Dawn",
        subtitle = "Warm cream silk, dusty rose & pine",
        family = ThemeFamily.ROSE_PINE,
        isDark = false,
        previewBackground = Color(0xFFFAF4ED),
        previewSurface = Color(0xFFF2E9E1),
        previewPrimary = Color(0xFFB4637A),
        previewSecondary = Color(0xFF907AA9),
        previewTertiary = Color(0xFF286983),
        previewText = Color(0xFF575279),
    ),
    ThemeDescriptor(
        id = ThemeId.NORD,
        displayName = "Nord",
        subtitle = "Arctic polar night & glacial frost",
        family = ThemeFamily.CLASSIC,
        isDark = true,
        previewBackground = Color(0xFF2E3440),
        previewSurface = Color(0xFF434C5E),
        previewPrimary = Color(0xFF88C0D0),
        previewSecondary = Color(0xFF81A1C1),
        previewTertiary = Color(0xFFA3BE8C),
        previewText = Color(0xFFECEFF4),
    ),
    ThemeDescriptor(
        id = ThemeId.DRACULA,
        displayName = "Dracula",
        subtitle = "High-contrast gothic violet & neon pink",
        family = ThemeFamily.CLASSIC,
        isDark = true,
        previewBackground = Color(0xFF282A36),
        previewSurface = Color(0xFF44475A),
        previewPrimary = Color(0xFFBD93F9),
        previewSecondary = Color(0xFFFF79C6),
        previewTertiary = Color(0xFF50FA7B),
        previewText = Color(0xFFF8F8F2),
    ),
    ThemeDescriptor(
        id = ThemeId.KANAGAWA_WAVE,
        displayName = "Kanagawa Wave",
        subtitle = "Sumi-ink indigo, wave blue & persimmon",
        family = ThemeFamily.CLASSIC,
        isDark = true,
        previewBackground = Color(0xFF1F1F28),
        previewSurface = Color(0xFF2A2A37),
        previewPrimary = Color(0xFF7E9CD8),
        previewSecondary = Color(0xFF957FB8),
        previewTertiary = Color(0xFFFFA066),
        previewText = Color(0xFFDCD7BA),
    ),
    ThemeDescriptor(
        id = ThemeId.EVERFOREST_DARK,
        displayName = "Everforest Dark",
        subtitle = "Calm woodland moss, sage & warm sand",
        family = ThemeFamily.CLASSIC,
        isDark = true,
        previewBackground = Color(0xFF2D353B),
        previewSurface = Color(0xFF343F44),
        previewPrimary = Color(0xFFA7C080),
        previewSecondary = Color(0xFF7FBBB3),
        previewTertiary = Color(0xFFDBBC7F),
        previewText = Color(0xFFD3C6AA),
    ),
)

/**
 * Complete catalog of all 16 Aperture themes (Material You + 15 handcrafted themes).
 */
val AllThemes: List<ThemeDescriptor> = listOf(MaterialYouDescriptor) + AllBuiltInThemes

private val DescriptorMap: Map<ThemeId, ThemeDescriptor> = AllThemes.associateBy { it.id }

fun ThemeId.descriptor(): ThemeDescriptor = DescriptorMap[this] ?: MaterialYouDescriptor
