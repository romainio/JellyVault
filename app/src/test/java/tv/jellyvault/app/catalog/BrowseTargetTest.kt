package tv.jellyvault.app.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.jellyvault.app.catalog.tmdb.TmdbDiscoverQuery
import tv.jellyvault.app.catalog.tmdb.TmdbMediaType
import tv.jellyvault.app.catalog.tmdb.TmdbSort
import java.time.LocalDate

class BrowseTargetTest {
    private val today = LocalDate.of(2026, 9, 27)

    private fun queries(target: BrowseTarget) = browseRows(target, today).mapNotNull { it.query() }

    private fun BrowseRowSpec.query() = (kind as? BrowseRowKind.Query)?.query ?: (kind as? BrowseRowKind.LongRow)?.query

    private fun genreRows(
        genre: CatalogGenre,
        type: TmdbMediaType = TmdbMediaType.MOVIE,
    ) = browseRows(BrowseTarget.Genre(genre, type), today)

    private fun kinds(target: BrowseTarget) = browseRows(target, today).map { it.kind }

    @Test
    fun genre_page_goes_from_highlights_to_themes_studios_countries_and_decades() {
        val rows = genreRows(CatalogGenre.ANIMATION)
        assertEquals(
            listOf(RowGroup.HIGHLIGHTS, RowGroup.THEMES, RowGroup.STUDIOS, RowGroup.COUNTRIES, RowGroup.DECADES),
            rows.map { it.group }.distinct(),
        )
        val (trends, fresh, top) = rows.map { it.kind as BrowseRowKind.LongRow }
        assertEquals(CatalogGenre.ANIMATION, trends.trendingIn)
        assertEquals(
            TmdbDiscoverQuery(TmdbMediaType.MOVIE, genreId = 16, minVotes = 200, minRating = 5.0, mainstreamOnly = true),
            trends.query,
        )
        assertEquals(LocalDate.of(2025, 9, 27), fresh.query.releasedAfter)
        assertEquals(200 to 50, fresh.query.minVotes to fresh.fallbackVotes)
        assertEquals(TmdbSort.RATING, top.query.sort)
        assertEquals(1000, top.query.minVotes)
        assertTrue(top.onePerSaga && !trends.onePerSaga)
        // Older films are the Classics: no Chaplin among the top rated comedies
        assertEquals(LocalDate.of(1990, 1, 1), top.query.releasedAfter)
        val classics = rows.last().query()!!
        assertEquals(LocalDate.of(1999, 12, 31), classics.releasedBefore)
        assertEquals(500, classics.minVotes)
        assertTrue(rows.mapNotNull { it.query()!!.companyId }.containsAll(listOf(3, 10342, 521)))
    }

    @Test
    fun every_genre_page_has_unique_titles_and_real_queries() {
        CatalogGenre.entries.forEach { genre ->
            TmdbMediaType.entries.forEach { type ->
                val rows = genreRows(genre, type)
                assertEquals("$genre $type", rows.size, rows.map { it.title }.toSet().size)
                assertEquals("$genre $type", rows.size, rows.map { it.kind }.toSet().size)
                assertTrue("$genre $type", rows.all { it.group != null && it.query()!!.mediaType == type })
                // The parts follow each other: a shortcut finds all of its part in one block
                assertEquals(rows.map { it.group!! }.sorted(), rows.map { it.group!! })
            }
        }
    }

    @Test
    fun there_is_no_horror_page_nor_horror_row() {
        CatalogGenre.OFFERED.forEach { genre ->
            TmdbMediaType.entries.forEach { type ->
                assertTrue("$genre $type", genreRows(genre, type).none { it.query()!!.let { q -> q.genreId == 27 || 27 in q.andGenreIds } })
            }
        }
    }

    @Test
    fun series_have_pages_for_kinds_tmdb_has_no_genre_for() {
        val mafia = genreRows(CatalogGenre.MAFIA, TmdbMediaType.TV).map { it.query()!! }
        assertTrue(mafia.all { 10391 in it.keywordIds && 16 in it.withoutGenreIds && 10767 in it.withoutGenreIds })
        // A genre row of a page that is no genre asks for that genre
        assertTrue(mafia.any { it.genreId == 18 && it.params(1)["with_genres"] == "18" })
        val miniseries = genreRows(CatalogGenre.MINISERIES, TmdbMediaType.TV)
        assertTrue(miniseries.all { it.query()!!.tvType == 2 })
        // TMDB's trending list does not tell a miniseries
        assertTrue(miniseries.none { (it.kind as BrowseRowKind.LongRow).trendingIn != null })
        assertTrue(genreRows(CatalogGenre.ANIME, TmdbMediaType.TV).all { it.query()!!.originalLanguages == listOf("ja") })
        assertEquals(80, gridQuery(BrowseTarget.Genre(CatalogGenre.MEDICAL, TmdbMediaType.TV))!!.minVotes)
        assertNull(gridQuery(BrowseTarget.Genre(CatalogGenre.MAFIA, TmdbMediaType.MOVIE)))
        assertTrue(genreRows(CatalogGenre.MAFIA, TmdbMediaType.MOVIE).isEmpty())
    }

    @Test
    fun long_genres_have_many_rows() {
        assertTrue(genreRows(CatalogGenre.DRAMA).size >= 35)
        assertTrue(genreRows(CatalogGenre.CRIME, TmdbMediaType.TV).size >= 28)
    }

    @Test
    fun see_more_finds_its_row_again() {
        val rows = genreRows(CatalogGenre.THRILLER)
        val target = BrowseTarget.GenreRow(CatalogGenre.THRILLER, TmdbMediaType.MOVIE, 12)
        assertEquals(rows[12], browseRow(target, today))
        assertNull(browseRow(target.copy(index = 999), today))
        assertTrue(browseRows(target, today).isEmpty())
        assertNull(gridQuery(target))
    }

    @Test
    fun series_pages_leave_news_reality_and_talk_shows_out_except_documentaries() {
        assertTrue(
            genreRows(CatalogGenre.COMEDY, TmdbMediaType.TV).all { it.query()!!.withoutGenreIds.containsAll(listOf(10763, 10764, 10767)) },
        )
        assertTrue(genreRows(CatalogGenre.DOCUMENTARY, TmdbMediaType.TV).none { 10764 in it.query()!!.withoutGenreIds })
    }

    @Test
    fun platforms_countries_and_miniseries() {
        val rows = genreRows(CatalogGenre.DRAMA, TmdbMediaType.TV)
        assertEquals(5, rows.count { it.group == RowGroup.PLATFORMS })
        assertTrue(rows.any { it.query()!!.networkIds == listOf(49, 3186) })
        val scandinavian = rows.single { it.query()!!.originCountry == "SE|DK|NO" }.query()!!
        // Foreign on purpose
        assertTrue(!scandinavian.mainstreamOnly)
        assertEquals("2", rows.single { it.query()!!.tvType != null }.query()!!.params(1)["with_type"])
    }

    @Test
    fun live_action_genres_never_show_cartoons() {
        val rows = queries(BrowseTarget.Genre(CatalogGenre.DRAMA, TmdbMediaType.MOVIE))
        assertTrue(rows.all { 16 in it.withoutGenreIds || 16 in it.andGenreIds })
        assertEquals(listOf(16), gridQuery(BrowseTarget.Genre(CatalogGenre.DRAMA, TmdbMediaType.MOVIE))!!.withoutGenreIds)
        assertTrue(queries(BrowseTarget.Genre(CatalogGenre.FAMILY, TmdbMediaType.MOVIE)).first().withoutGenreIds.isEmpty())
    }

    @Test
    fun stand_up_is_its_own_genre_and_comedy_leaves_it_out() {
        val standUp = queries(BrowseTarget.Genre(CatalogGenre.STAND_UP, TmdbMediaType.MOVIE))
        assertTrue(standUp.all { it.keywordIds == listOf(9716, 376694) && it.genreId == 35 })
        assertTrue(standUp.any { it.originalLanguages == listOf("fr") })
        assertEquals(20, gridQuery(BrowseTarget.Genre(CatalogGenre.STAND_UP, TmdbMediaType.MOVIE))!!.minVotes)
        assertTrue(browseRows(BrowseTarget.Genre(CatalogGenre.STAND_UP, TmdbMediaType.TV), today).isEmpty())
        val comedy = queries(BrowseTarget.Genre(CatalogGenre.COMEDY, TmdbMediaType.MOVIE))
        assertTrue(comedy.all { it.withoutKeywordIds == listOf(9716, 376694) })
    }

    @Test
    fun highlights_and_themes_do_not_repeat_each_other() {
        val rows = genreRows(CatalogGenre.COMEDY)

        fun dedupe(group: RowGroup) = rows.filter { it.group == group }.map { (it.kind as BrowseRowKind.LongRow).dedupe }.toSet()
        assertEquals(setOf(RowDedupe.HIGHLIGHT), dedupe(RowGroup.HIGHLIGHTS))
        assertEquals(setOf(RowDedupe.THEME, RowDedupe.AFTER_HIGHLIGHTS), dedupe(RowGroup.THEMES))
        assertEquals(setOf(RowDedupe.AFTER_HIGHLIGHTS), dedupe(RowGroup.DECADES))
        assertEquals(setOf(RowDedupe.NONE), dedupe(RowGroup.COUNTRIES))
    }

    @Test
    fun series_genre_uses_the_series_genre_id_and_has_no_studio_rows() {
        val rows = genreRows(CatalogGenre.ACTION, TmdbMediaType.TV)
        assertTrue(rows.none { it.group == RowGroup.STUDIOS })
        assertTrue(rows.all { it.query()!!.genreId == 10759 })
        assertEquals(200, rows.last().query()!!.minVotes)
    }

    @Test
    fun studio_page_has_no_gems_dedupes_its_rows_and_ends_with_its_sagas() {
        val rows = browseRows(BrowseTarget.Studio(CatalogStudio.PIXAR), today)
        val studio = queries(BrowseTarget.Studio(CatalogStudio.PIXAR))
        assertEquals(4, studio.size)
        assertTrue(studio.all { it.companyId == 3 && it.genreId == null })
        assertTrue(studio.none { it.mainstreamOnly || it.maxVotes != null })
        val (popular, _, top, classics) = rows.map { it.kind as? BrowseRowKind.Query }
        assertEquals(300, top!!.query.minVotes)
        assertEquals(listOf(popular!!.query), top.exclude)
        assertEquals(listOf(popular.query, top.query), classics!!.exclude)
        val sagas = rows.drop(4)
        assertEquals(BrowseRowKind.CollectionParts(10194), sagas.first().kind)
        assertTrue(sagas.all { it.titleFromCollection })
        val network = queries(BrowseTarget.Network(CatalogNetwork.HBO))
        assertTrue(network.all { it.networkId == 49 && it.mediaType == TmdbMediaType.TV })
    }

    @Test
    fun marvel_is_popular_then_its_sagas_then_every_film_in_release_order() {
        val kinds = kinds(BrowseTarget.Studio(CatalogStudio.MARVEL_STUDIOS))
        assertEquals(TmdbSort.POPULARITY, (kinds.first() as BrowseRowKind.Query).query.sort)
        assertEquals(BrowseRowKind.CollectionParts(86311), kinds[1])
        assertEquals(9, kinds.count { it is BrowseRowKind.CollectionParts })
        val releaseOrder = kinds.last() as BrowseRowKind.Query
        assertEquals(TmdbSort.RELEASE_ASC, releaseOrder.query.sort)
        // Every MCU film, not the first 20; no cartoons or shorts
        assertEquals(3, releaseOrder.pages)
        assertEquals(LocalDate.of(2008, 1, 1), releaseOrder.query.releasedAfter)
        assertEquals(listOf(16), releaseOrder.query.withoutGenreIds)
    }

    @Test
    fun disney_rows_are_kinds_of_disney_films() {
        val rows = queries(BrowseTarget.Studio(CatalogStudio.WALT_DISNEY))
        val (popular, classics, recent, pixar, princesses) = rows
        assertEquals(2, popular.companyId)
        assertEquals(16, classics.genreId)
        assertEquals(LocalDate.of(2005, 12, 31), classics.releasedBefore)
        assertEquals(listOf(2, 6125, 3166), classics.companyIds)
        assertEquals(LocalDate.of(2006, 1, 1), recent.releasedAfter)
        assertEquals(3, pixar.companyId)
        assertTrue(7376 in princesses.keywordIds)
        val (remakes, adventures) = rows.drop(5)
        assertEquals(listOf(16), remakes.withoutGenreIds)
        assertTrue(245230 in remakes.keywordIds)
        assertEquals(remakes.keywordIds, adventures.withoutKeywordIds)
        assertEquals(BrowseRowKind.CollectionParts(295), kinds(BrowseTarget.Studio(CatalogStudio.WALT_DISNEY)).last())
    }

    @Test
    fun saga_has_one_row_and_no_grid() {
        val target = BrowseTarget.Saga(CatalogSaga.TOY_STORY)
        assertEquals(listOf(BrowseRowKind.SagaParts(CatalogSaga.TOY_STORY)), browseRows(target, today).map { it.kind })
        assertNull(gridQuery(target))
    }

    @Test
    fun grid_is_the_popular_query_and_missing_for_genres_without_series() {
        assertEquals(
            TmdbDiscoverQuery(TmdbMediaType.MOVIE, companyId = 420, minVotes = 200, minRating = 5.0),
            gridQuery(BrowseTarget.Studio(CatalogStudio.MARVEL_STUDIOS)),
        )
        assertNull(gridQuery(BrowseTarget.Genre(CatalogGenre.MUSIC, TmdbMediaType.TV)))
        assertTrue(browseRows(BrowseTarget.Genre(CatalogGenre.MUSIC, TmdbMediaType.TV), today).isEmpty())
    }

    @Test
    fun new_titles_need_fewer_votes_for_studios_and_networks() {
        assertEquals(50, queries(BrowseTarget.Studio(CatalogStudio.A24))[1].minVotes)
        assertEquals(50, queries(BrowseTarget.Network(CatalogNetwork.ARTE))[1].minVotes)
        assertEquals(200, queries(BrowseTarget.Genre(CatalogGenre.DRAMA, TmdbMediaType.MOVIE))[1].minVotes)
    }

    @Test
    fun free_targets_browse_like_catalogue_ones() {
        val company = browseRows(BrowseTarget.AnyCompany(3, "Pixar"), today)
        assertEquals(browseRows(BrowseTarget.Studio(CatalogStudio.PIXAR), today), company)
        assertTrue(queries(BrowseTarget.AnyNetwork(49, "HBO")).all { it.networkId == 49 && it.mediaType == TmdbMediaType.TV })
        assertEquals(
            listOf(BrowseRowKind.CollectionParts(10194)),
            browseRows(BrowseTarget.AnyCollection(10194, "Toy Story"), today).map { it.kind },
        )
        assertNull(gridQuery(BrowseTarget.AnyCollection(10194, "Toy Story")))
    }

    @Test
    fun cartoons_are_animation_from_animation_studios() {
        val rows = genreRows(CatalogGenre.CARTOONS)
        assertTrue(rows.all { it.query()!!.genreId == 16 })
        // A studio row is that studio alone, the others any of the animation studios
        assertTrue(rows.filter { it.group != RowGroup.STUDIOS }.all { it.query()!!.companyIds.containsAll(listOf(6125, 3, 10342)) })
        assertTrue(rows.any { it.query()!!.companyIds == listOf(3) })
        assertTrue(genreRows(CatalogGenre.CARTOONS, TmdbMediaType.TV).isEmpty())
    }

    @Test
    fun keyword_genres_keep_their_keyword_in_every_row() {
        val superheroes = genreRows(CatalogGenre.SUPERHEROES)
        assertTrue(superheroes.all { it.query()!!.params(1)["with_keywords"]!!.startsWith("9715") })
        // No trends: TMDB's trending list has no keywords
        assertNull((superheroes.first().kind as BrowseRowKind.LongRow).trendingIn)
        // A theme of a keyword genre asks for both keywords
        assertTrue(superheroes.any { it.query()!!.params(1)["with_keywords"] == "9715,155030" })
        assertTrue(
            queries(BrowseTarget.Genre(CatalogGenre.TRUE_STORY, TmdbMediaType.TV)).all {
                it.params(1)["with_keywords"]!!.startsWith("9672")
            },
        )
        assertTrue(genreRows(CatalogGenre.SPORTS, TmdbMediaType.TV).isEmpty())
    }
}
