package org.churchpresenter.theme

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class AppSpacingTest {

    private val spacing = AppTheme.spacing

    @Test
    fun `the steps grow from the smallest to the largest`() {
        val steps = with(spacing) { listOf(xxs, xs, s, m, l, xl, xxl) }

        assertEquals(listOf(2.dp, 4.dp, 6.dp, 8.dp, 12.dp, 16.dp, 24.dp), steps)
    }

    @Test
    fun `the middle steps are the corner radii's`() {
        assertEquals(
            listOf(AppRadius.XS, AppRadius.S, AppRadius.M, AppRadius.L, AppRadius.XL),
            with(spacing) { listOf(xs, s, m, l, xl) },
        )
    }
}
