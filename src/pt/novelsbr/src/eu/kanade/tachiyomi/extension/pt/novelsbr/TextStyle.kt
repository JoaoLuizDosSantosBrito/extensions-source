package eu.kanade.tachiyomi.extension.pt.novelsbr

import android.content.SharedPreferences
import android.graphics.Typeface
import androidx.preference.ListPreference
import androidx.preference.PreferenceScreen
import kotlinx.serialization.Serializable

internal interface Option {
    val label: String
    val name: String
}

internal enum class Theme(override val label: String, val background: Int, val foreground: Int, val edgeMark: Int) : Option {
    DARK("Escuro", 0xFF1B1B1D.toInt(), 0xFFD6D3CE.toInt(), 0xFF484848.toInt()),
    BLACK("Preto", 0xFF000000.toInt(), 0xFFC8C8C8.toInt(), 0xFF484848.toInt()),
    SEPIA("Sépia", 0xFFF4ECD8.toInt(), 0xFF3F3226.toInt(), 0xFFB8B09F.toInt()),
    LIGHT("Claro", 0xFFFFFFFF.toInt(), 0xFF1F1F1F.toInt(), 0xFFB4B4B4.toInt()),
}

internal enum class FontSize(override val label: String, val pixels: Float) : Option {
    SMALL("Pequena", 40f),
    MEDIUM("Média", 46f),
    LARGE("Grande", 54f),
    HUGE("Muito grande", 64f),
}

internal enum class Font(override val label: String, val family: String) : Option {
    SANS("Sem serifa", "sans-serif"),
    SERIF("Com serifa", "serif"),
    CONDENSED("Condensada", "sans-serif-condensed"),
    MONOSPACE("Monoespaçada", "monospace"),
    ;

    val typeface: Typeface get() = Typeface.create(family, Typeface.NORMAL)
}

internal enum class Spacing(override val label: String, val multiplier: Float) : Option {
    COMPACT("Compacto", 1.1f),
    NORMAL("Normal", 1.3f),
    WIDE("Amplo", 1.55f),
}

internal enum class Margin(override val label: String, val pixels: Int) : Option {
    NARROW("Estreitas", 40),
    MEDIUM("Médias", 72),
    WIDE("Largas", 112),
}

@Serializable
internal class TextStyle(
    val theme: Theme = Theme.DARK,
    val size: FontSize = FontSize.MEDIUM,
    val font: Font = Font.SANS,
    val spacing: Spacing = Spacing.NORMAL,
    val margin: Margin = Margin.MEDIUM,
)

private const val THEME_KEY = "text_theme"
private const val SIZE_KEY = "text_size"
private const val FONT_KEY = "text_font"
private const val SPACING_KEY = "text_spacing"
private const val MARGIN_KEY = "text_margin"

internal fun SharedPreferences.textStyle() = TextStyle(
    theme = option(THEME_KEY, Theme.entries, Theme.DARK),
    size = option(SIZE_KEY, FontSize.entries, FontSize.MEDIUM),
    font = option(FONT_KEY, Font.entries, Font.SANS),
    spacing = option(SPACING_KEY, Spacing.entries, Spacing.NORMAL),
    margin = option(MARGIN_KEY, Margin.entries, Margin.MEDIUM),
)

private fun <T : Option> SharedPreferences.option(key: String, options: List<T>, default: T): T {
    val name = getString(key, default.name)
    return options.first { it.name == name }
}

internal fun PreferenceScreen.addTextStylePreferences() {
    addOptions(THEME_KEY, "Tema", Theme.entries, Theme.DARK)
    addOptions(SIZE_KEY, "Tamanho da letra", FontSize.entries, FontSize.MEDIUM)
    addOptions(FONT_KEY, "Fonte", Font.entries, Font.SANS)
    addOptions(SPACING_KEY, "Espaçamento entre linhas", Spacing.entries, Spacing.NORMAL)
    addOptions(MARGIN_KEY, "Margens laterais", Margin.entries, Margin.MEDIUM)
}

private fun PreferenceScreen.addOptions(key: String, title: String, options: List<Option>, default: Option) {
    ListPreference(context).apply {
        this.key = key
        this.title = title
        summary = "%s\nCapítulos já abertos ou baixados mantêm a aparência antiga até limpar o cache ou baixar de novo."
        entries = options.map { it.label }.toTypedArray()
        entryValues = options.map { it.name }.toTypedArray()
        setDefaultValue(default.name)
    }.let(::addPreference)
}
