package tv.jellyvault.app.ui.main

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderOverviewTest {
    @Test
    fun overview_box_fits_its_lines_at_the_new_line_height() {
        // bodyMedium is 14 sp on a 21 sp line: 3 lines need 63 dp, 2 lines 42 dp, plus 2 dp for the descenders
        assertEquals(65.dp, headerOverviewHeight(HOME_OVERVIEW_LINES))
        assertEquals(44.dp, headerOverviewHeight(2))
        assertEquals(5, tv.jellyvault.app.ui.detail.DETAIL_OVERVIEW_LINES)
    }

    @Test
    fun header_is_tall_enough_for_logo_details_callout_and_three_lines() {
        // logo 70 + 4 + details 21 + 8 + callout 21 + 8 + overview 65 = 197 dp
        assertEquals(true, tv.jellyvault.app.ui.components.HeaderUtils.height >= 197.dp)
    }
}
