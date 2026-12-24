package com.uwu.animex.ui.notifications

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.uwu.animex.R
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Moon
import io.github.wolfeleo2.solaricons.lineduotone.MoonSleep
import io.github.wolfeleo2.solaricons.lineduotone.Sun2
import java.util.Calendar

internal const val MIKU_GREETING_TITLE = "Hatsune Miku"

internal enum class GreetingTimeSlot(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val presets: List<String>,
) {
    MORNING(
        labelRes = R.string.admin_notify_preset_morning,
        icon = SolarIcons.LineDuotone.Sun2.imageVector,
        presets =
            listOf(
                "Pagi~! Matahari udah naik nih! Jangan lupa sarapan dulu ya biar semangatmu penuh seharian, Miku dukung dari sini!",
                "Halo, selamat pagi! Miku udah siap nemenin harimu nih~ Yuk bangun pelan-pelan, tarik napas, terus gas mulai aktivitas hari ini!",
                "Pagi banget nih, udah melek belum? Sebelum sibuk, boleh banget lho intip episode baru hari ini biar mood langsung naik~",
                "Selamat pagi~! Semoga harimu secerah pagi ini ya! Apa pun rencanamu hari ini, Miku yakin kamu pasti bisa lewatin dengan keren!",
                "Pagi semuanya! Miku baru aja pemanasan nyanyi nih, hehe. Kamu juga jangan lupa stretching bentar sama minum air putih dulu ya!",
                "Hai, selamat pagi! Miku cuma mau bilang semangat buat hari ini~ Kalau lagi butuh hiburan, tinggal mampir aja ke AnimeX ya!",
                "Pagi~! Masih ngantuk ya? Nggak apa-apa, pelan-pelan aja kok~ Yang penting jangan sampai skip sarapan biar nggak lemes!",
                "Selamat pagi! Miku kirimin ekstra semangat buat kamu hari ini~ Yuk jalanin hari dengan santai tapi tetap ceria!",
                "Pagi~! Jadwal anime hari ini udah nungguin lho, tapi beresin dulu ya urusan paginya biar nanti nontonnya makin puas~",
                "Halo pagi! Hari baru, energi baru~ Miku harap hari ini banyak hal seru yang bikin kamu senyum-senyum sendiri ya!",
            ),
    ),
    NOON(
        labelRes = R.string.admin_notify_preset_noon,
        icon = SolarIcons.LineDuotone.Sun2.imageVector,
        presets =
            listOf(
                "Siang~! Udah masuk jam istirahat nih! Jangan lupa makan siang sama minum air yang cukup ya, jangan sampai telat~",
                "Halo, selamat siang! Gimana harimu sejauh ini? Kalau mulai capek, rehat bentar yuk sambil nonton satu episode bareng Miku!",
                "Siang semuanya! Cuaca lagi panas-panasnya nih, jaga kondisi ya! Istirahat sebentar biar tenagamu balik lagi~",
                "Hai, siang! Miku mampir bentar cuma mau ngingetin: sibuk boleh, tapi makan siang nggak boleh kelewat lho!",
                "Selamat siang~! Setengah hari udah kamu lewatin dengan mantap! Yuk isi ulang mood dulu sambil cek rilisan baru di AnimeX!",
                "Siang~! Kalau kepala lagi penuh banget, coba rebahan atau tarik napas bentar dulu ya. Miku temenin istirahat siangmu dari sini~",
                "Halo siang! Lagi jam istirahat kan? Pas banget nih buat nyicil satu episode dari daftar tontonanmu yang kemarin~",
                "Selamat siang! Panas gini paling enak cari minum yang segar terus santai bentar. Habis itu lanjut lagi dengan semangat baru ya!",
                "Siang~! Miku mau ngecek nih, udah makan belum? Jangan lupa isi tenaga ya, perjalanan hari ini masih lanjut!",
                "Halo, selamat siang! Semoga urusanmu siang ini lancar semua ya~ Kalau butuh hiburan singkat, Miku selalu siap nemenin di AnimeX!",
            ),
    ),
    AFTERNOON(
        labelRes = R.string.admin_notify_preset_afternoon,
        icon = SolarIcons.LineDuotone.MoonSleep.imageVector,
        presets =
            listOf(
                "Sore~! Langit udah mulai adem nih, waktunya pelan-pelan lepasin capek hari ini! Kamu udah keren banget kok hari ini~",
                "Halo, selamat sore! Aktivitas hari ini udah hampir kelar kan? Yuk siap-siap santai sambil lanjutin anime favoritmu bareng Miku!",
                "Sore semuanya! Miku suka banget suasana jam segini~ Ambil camilan, cari posisi paling nyaman, terus nikmatin waktu soremu ya!",
                "Selamat sore~! Makasih ya udah berjuang maksimal hari ini! Sekarang waktunya kamu istirahat dan manjain diri sebentar~",
                "Hai, sore! Sebelum malam datang, yuk intip dulu ada episode baru apa aja yang baru rilis hari ini di AnimeX~",
                "Sore~! Angin sore paling pas ditemenin tontonan seru. Jangan lupa mandi sama istirahat ya biar badan tetap segar sampai malam!",
                "Halo, selamat sore! Hari yang panjang akhirnya mulai reda juga. Miku kasih tepuk tangan buat kerja kerasmu hari ini, mantap banget!",
                "Selamat sore~! Kalau tadi harimu agak berat, tarik napas lega dulu ya. Biar Miku temenin soremu supaya mood-nya balik enak lagi!",
                "Sore semuanya! Jangan lupa isi perut dulu sebelum maraton anime nanti malam ya. Miku tungguin di AnimeX~",
                "Halo sore! Matahari sebentar lagi pamit, kamu juga jangan lupa istirahat ya. Yuk tutup sore ini dengan suasana yang santai~",
            ),
    ),
    NIGHT(
        labelRes = R.string.admin_notify_preset_night,
        icon = SolarIcons.LineDuotone.Moon.imageVector,
        presets =
            listOf(
                "Malam~! Waktunya santai maksimal nih! Mau lanjut nonton berapa episode bareng Miku? Tapi jangan sampai begadang banget ya~",
                "Halo, selamat malam! Hari ini kamu udah hebat banget~ Sebelum tidur, yuk rileks bentar sambil nonton satu episode biar makin nyenyak!",
                "Malam semuanya! Jam segini paling pas buat santai sendirian. Miku temenin dari sini, jangan lupa atur kecerahan layar biar mata tetap nyaman ya~",
                "Hai, selamat malam! Udah makan malam belum? Habis kenyang, enak banget nih rebahan sambil cek anime terbaru di AnimeX~",
                "Selamat malam~! Kalau mata udah mulai berat, nggak apa-apa lanjut besok aja ya! Istirahat yang cukup lebih penting kata Miku~",
                "Malam~! Semoga malammu tenang dan semua rasa capek hari ini pelan-pelan hilang ya. Santai dulu aja malam ini!",
                "Halo malam! Maraton anime emang bikin lupa waktu, tapi janji sama Miku jangan lupa tidur yang cukup ya biar besok bangun tetap segar~",
                "Selamat malam semuanya! Kalau malam ini kamu mau langsung tidur, selamat istirahat dan mimpi indah ya! Sampai ketemu besok bareng Miku~",
                "Malam~! Makasih udah mampir hari ini ya! Yuk nikmatin malam dengan santai, pilih tontonan favoritmu, dan lepasin semua penat~",
                "Halo, selamat malam! Buat kamu yang udah capek seharian, yuk rebahan dan istirahat yang nyenyak ya. Miku jagain dari sini~",
            ),
    ),
    ;

    fun randomExcluding(current: String): String {
        val candidates = presets.filterNot { it == current }
        return (candidates.ifEmpty { presets }).random()
    }

    companion object {
        fun forCurrentHour(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): GreetingTimeSlot =
            when (hour) {
                in 4..10 -> MORNING
                in 11..14 -> NOON
                in 15..17 -> AFTERNOON
                else -> NIGHT
            }
    }
}
