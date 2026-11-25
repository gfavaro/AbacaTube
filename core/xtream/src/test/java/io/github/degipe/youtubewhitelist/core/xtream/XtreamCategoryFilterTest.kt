package io.github.degipe.youtubewhitelist.core.xtream

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class XtreamCategoryFilterTest {

    @Test
    fun `flags adult category names in several spellings`() {
        listOf(
            "Adultos ♠️ Onlyfans & Privacy",
            "Adultos ♠️ Brasileirinhas XXX",
            "ADULT Movies",
            "Filmes +18",
            "18+ Series",
            "Hentai",
            "Erótico",
            "Porn Hub",
            "Sexo e Fantasia"
        ).forEach { assertThat(XtreamCategoryFilter.isAdult(it)).isTrue() }
    }

    @Test
    fun `keeps kid friendly names`() {
        listOf("▶️ Desenhos", "▶️ Disney", "Animação & Infantil", "Novelas BR", "Cursos Variados")
            .forEach { assertThat(XtreamCategoryFilter.isAdult(it)).isFalse() }
    }

    @Test
    fun `does not trip on words that merely contain a keyword`() {
        // "Sussex", "Essex" contain "sex"; "Adulthood" is fine as a word boundary check target
        assertThat(XtreamCategoryFilter.isAdult("Sussex Stories")).isFalse()
        assertThat(XtreamCategoryFilter.isAdult("Essex Documentaries")).isFalse()
    }

    @Test
    fun `filterSafe removes adult categories`() {
        val cats = listOf(XtreamSeriesCategory("1", "Desenhos"), XtreamSeriesCategory("2", "Adultos XXX"))
        assertThat(XtreamCategoryFilter.filterSafe(cats)).containsExactly(XtreamSeriesCategory("1", "Desenhos"))
    }
}
