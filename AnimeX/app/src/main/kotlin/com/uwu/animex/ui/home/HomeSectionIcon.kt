package com.uwu.animex.ui.home

import androidx.compose.ui.graphics.vector.ImageVector
import com.uwu.animex.data.local.HomeSection
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Book2
import io.github.wolfeleo2.solaricons.lineduotone.CalendarDate
import io.github.wolfeleo2.solaricons.lineduotone.ChatRoundLine
import io.github.wolfeleo2.solaricons.lineduotone.DocumentText
import io.github.wolfeleo2.solaricons.lineduotone.Fire
import io.github.wolfeleo2.solaricons.lineduotone.History
import io.github.wolfeleo2.solaricons.lineduotone.HourglassLine
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.Ranking
import io.github.wolfeleo2.solaricons.lineduotone.StarShine
import io.github.wolfeleo2.solaricons.lineduotone.Stars

val HomeSection.icon: ImageVector
    get() =
        when (this) {
            HomeSection.Greeting -> SolarIcons.LineDuotone.ChatRoundLine.imageVector
            HomeSection.Cuplix -> SolarIcons.LineDuotone.PlayCircle.imageVector
            HomeSection.Manra -> SolarIcons.LineDuotone.Book2.imageVector
            HomeSection.ContinueWatching -> SolarIcons.LineDuotone.History.imageVector
            HomeSection.NewEpisodes -> SolarIcons.LineDuotone.StarShine.imageVector
            HomeSection.Hot -> SolarIcons.LineDuotone.Fire.imageVector
            HomeSection.NewTitles -> SolarIcons.LineDuotone.Stars.imageVector
            HomeSection.Today -> SolarIcons.LineDuotone.CalendarDate.imageVector
            HomeSection.Waiting -> SolarIcons.LineDuotone.HourglassLine.imageVector
            HomeSection.Popular -> SolarIcons.LineDuotone.Ranking.imageVector
            HomeSection.News -> SolarIcons.LineDuotone.DocumentText.imageVector
        }
