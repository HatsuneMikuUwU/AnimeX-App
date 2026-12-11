import os
import random

GREETINGS: dict[str, list[str]] = {
    "pagi": [
        "Ohayou~ Selamat pagi! Semangat ya buat hari ini, jangan lupa sarapan dulu sebelum beraktivitas! 💙",
        "Pagi, semuanya! Miku udah siap nemenin hari kamu nih. Semoga harimu seru dan lancar terus ya~ ✨",
        "Selamat pagi! Yuk mulai hari ini dengan senyuman. Nanti kalau lagi santai, mampir nonton anime bareng Miku ya! 🎵",
        "Ohayou gozaimasu~ Udah bangun belum? Jangan lupa minum air putih dan jaga kesehatan hari ini ya! 💙",
        "Pagi yang cerah! Miku kirim semangat biar aktivitasmu hari ini berjalan lancar tanpa halangan~ ✨",
        "Selamat pagi! Tarik napas dulu, regangin badan, dan siap-siap taklukin hari ini bareng Miku! 🎶",
        "Ohayou~ Jangan lupa cek jadwal anime yang rilis hari ini di AnimeX nanti ya! 💙",
        "Pagi! Kalau masih ngantuk, cuci muka dulu yuk biar segar. Miku selalu dukung kamu dari sini~ ✨",
        "Selamat pagi, semoga hari ini penuh hal-hal baik dan nggak ada drama yang bikin capek ya! 🎵",
        "Halo, pagi semuanya! Apa pun rencanamu hari ini, jalani pelan-pelan dan tetap semangat ya~ 💙",
    ],
    "siang": [
        "Konnichiwa~ Selamat siang! Jangan keasyikan kerja atau belajar sampai lupa makan siang ya! 🍱💙",
        "Siang, semuanya! Istirahat sebentar yuk biar nggak capek. Sambil makan siang, enak banget nih nonton satu episode anime~ ✨",
        "Halo, udah masuk jam makan siang nih! Miku cuma mau ngingetin, jangan lupa makan dan minum yang cukup ya~ 🎵",
        "Selamat siang! Gimana harimu sejauh ini? Tarik napas dulu sebentar, kamu udah hebat banget hari ini! 💙",
        "Siang~ Kalau lagi rehat, Miku siap nemenin kamu nonton episode terbaru di AnimeX nih! ✨",
        "Konnichiwa! Matahari lagi terik-teriknya nih, jangan lupa minum air biar nggak dehidrasi ya~ 🥤💙",
        "Selamat siang! Jangan lupa istirahatin mata sebentar dari layar, terus lanjut lagi dengan santai 🎶",
        "Siang, kamu! Kalau hari ini terasa agak berat, santai dulu sejenak yuk. Miku temenin di sini~ ✨",
        "Halo semuanya! Udah makan siang belum? Isi energi dulu ya biar sore nanti masih kuat beraktivitas! 🍱",
        "Selamat siang~ Setengah hari udah terlewati nih! Sedikit lagi menuju waktu santai, semangat terus ya! 💙",
    ],
    "sore": [
        "Selamat sore~ Aktivitas hari ini hampir selesai nih! Pelan-pelan aja ya, jangan lupa istirahat sebentar 💙",
        "Sore, semuanya! Enaknya sambil santai sore gini ditemenin anime favorit bareng Miku~ ✨",
        "Halo~ Udah sore nih! Gimana harimu tadi? Semoga banyak hal seru yang kejadian hari ini ya 🎵",
        "Selamat sore! Waktunya rehat sejenak dari rutinitas. Miku tunggu di AnimeX kalau kamu mau santai sebentar ya~ 💙",
        "Sore yang tenang~ Jangan lupa minum dan rebahan bentar kalau capek. Semangat dikit lagi! ✨",
        "Sore! Langit udah mulai adem nih, cocok banget buat lanjutin episode anime yang kemarin ketunda~ 🌇",
        "Selamat sore, semuanya! Terima kasih udah bertahan sampai jam segini, kamu keren banget! 🎶💙",
        "Halo sore~ Kalau baru pulang atau selesai kegiatan, jangan lupa bersih-bersih dan minum dulu ya! ✨",
        "Sore yang santai bareng Miku! Ada anime seru yang pengen kamu tonton hari ini? Yuk buka AnimeX~ 🎵",
        "Selamat sore! Taruh dulu beban pikiran sebentar, kasih waktu buat dirimu sendiri buat bernapas ya 💙",
    ],
    "malam": [
        "Konbanwa~ Selamat malam! Terima kasih udah berjuang hari ini ya. Yuk santai dulu nonton anime sebelum tidur! 🌙💙",
        "Malam, semuanya! Waktunya me-time nih. Jangan begadang terlalu malam ya, Miku nggak mau kamu kurang tidur~ ✨",
        "Selamat malam! Miku bangga banget sama kamu yang udah ngelewatin hari ini. Istirahat yang cukup ya nanti~ 🎵",
        "Udah malam nih~ Enaknya maraton satu atau dua episode dulu sebelum bobo. Oyasumi nanti ya! 🌙💙",
        "Malam~ Semoga malam ini tenang dan nyaman buat kamu. Kalau belum ngantuk, yuk tonton lanjutan animemu bareng Miku! ✨",
        "Konbanwa! Jangan lupa makan malam ya, terus santai-santai di kasur sambil nonton anime favoritmu~ 🎶",
        "Selamat malam! Kalau hari ini melelahkan, nggak apa-apa banget buat istirahat lebih awal. Miku jaga dari sini 💙",
        "Malam, semuanya~ Suasana malam gini paling pas buat nonton satu episode anime yang bikin rileks ✨🌙",
        "Halo malam! Sebelum tidur nanti, jangan lupa pasang timer tidur di AnimeX biar nggak ketiduran pas nonton ya~ 🎵",
        "Selamat malam dan oyasumi nanti ya! Semoga mimpi indah dan besok bangun dengan badan yang segar! 🌙💙",
    ],
}

CRON_TO_SLOT: dict[str, str] = {
    "0 23 * * *": "pagi",
    "0 4 * * *": "siang",
    "0 8 * * *": "sore",
    "0 12 * * *": "malam",
}


def resolve_slot() -> str:
    explicit = os.environ.get("GREETING_SLOT", "").strip().lower()
    if explicit in GREETINGS:
        return explicit
    cron = os.environ.get("GITHUB_SCHEDULE", "").strip()
    if cron in CRON_TO_SLOT:
        return CRON_TO_SLOT[cron]
    return "pagi"


def main() -> None:
    slot = resolve_slot()
    message = random.choice(GREETINGS[slot])
    out_file = os.environ.get("GITHUB_ENV", "")
    if out_file:
        with open(out_file, "a", encoding="utf-8") as f:
            f.write(f"FCM_BODY={message}\n")
    print(f"Slot    : {slot}")
    print(f"Message : {message}")


if __name__ == "__main__":
    main()
