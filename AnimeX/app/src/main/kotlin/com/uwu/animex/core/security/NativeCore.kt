package com.uwu.animex.core.security

object NativeCore {
    const val SECRET_MAL = 0
    const val SECRET_ANILIST = 1
    const val SECRET_GATE = 2

    const val GATE_SETUP = 0
    const val HOME_LIST = 1
    const val HOME_SECTION = 2
    const val HOME_NEW_EPISODE = 3
    const val SCHEDULE = 4
    const val EXPLORE_MOVIE = 5
    const val FIND = 6
    const val DETAIL = 7
    const val EPISODE_LIST = 8
    const val TRAILER_MOVIE = 9
    const val TRAILER_GLOBAL = 10
    const val STREAM = 11
    const val EXPLORE_DATA = 12
    const val EXPLORE_GENRE = 13
    const val EXPLORE_YEAR = 14
    const val AUTH_LOGIN = 15
    const val USER_PROFILE = 16
    const val DISCUSSION_LIST = 17
    const val DISCUSSION_POST = 18
    const val DISCUSSION_DELETE = 19
    const val DISCUSSION_EDIT = 20
    const val DISCUSSION_REPORT = 21
    const val COMMENT_LIST = 22
    const val COMMENT_POST = 23
    const val COMMENT_DELETE = 24
    const val COMMENT_EDIT = 25
    const val COMMENT_REPORT = 26
    const val COMMENT_ACTION = 27
    const val REPLY_LIST = 28
    const val REPLY_POST = 29
    const val HOME_CUPLIX = 30
    const val FYP_SCROLL = 31
    const val FYP_VIEW = 32
    const val FYP_LIKE = 33
    const val FYP_SERVER = 34
    const val FYP_COMMENT_LIST = 35
    const val FYP_COMMENT_POST = 36
    const val FYP_COMMENT_DELETE = 37
    const val FYP_COMMENT_EDIT = 38
    const val FYP_COMMENT_REPORT = 39
    const val AUTH_GUEST = 40
    const val AUTH_REFRESH = 41
    const val AUTH_LOGOUT = 42
    const val MOVIE_POSTER_LIST = 43
    const val MOVIE_POSTER_ACTION = 44
    const val MOVIE_POSTER_REPORT = 45
    const val MOVIE_POSTER_DELETE = 46
    const val MOVIE_POSTER_UPLOAD = 47
    const val MOVIE_COVER_LIST = 48
    const val MOVIE_COVER_ACTION = 49
    const val MOVIE_COVER_REPORT = 50
    const val MOVIE_COVER_DELETE = 51
    const val MOVIE_COVER_UPLOAD = 52
    const val USER_FAVORITE_DO = 53
    const val USER_FAVORITE_UN = 54
    const val USER_FAVORITE_MOVIE = 55
    const val USER_PROFILE_USERNAME = 56
    const val USER_PROFILE_EMAIL = 57
    const val USER_PROFILE_PASSWORD = 58
    const val USER_FAVORITE_SHARE = 59
    const val USER_HISTORY_MOVIE = 60
    const val USER_HISTORY_DO = 61
    const val USER_HISTORY_EPISODE = 62
    const val USER_HISTORY_REMOVE = 63
    const val PROFILE_OTHER = 64
    const val PROFILE_MOVIE = 65
    const val USER_PROFILE_LIKE = 66
    const val USER_PROFILE_VIEW = 67
    const val USER_REPORT_DO = 68
    const val CHAT_DATA = 69
    const val CHAT_DO = 70
    const val CHAT_EDIT = 71
    const val CHAT_DELETE = 72
    const val CHAT_REPORT = 73
    const val USER_FIND = 74
    const val USER_REPORT_UN = 75
    const val USER_AUTH_DEVICE = 76
    const val AUTH_LOGOUT_ALL = 77
    const val REPLY_ACTION = 78
    const val REPLY_EDIT = 79
    const val REPLY_DELETE = 80
    const val REPLY_REPORT = 81
    const val MOVIE_CONTRIBUTOR_LIST = 82
    const val EPISODE_REPORT = 83
    const val STREAM_USE_SERVER_USER = 84
    const val MOVIE_POSTER_QUEUE = 85
    const val USER_MOVIE_EDIT = 86
    const val USER_NOTIFICATION_LIST = 87
    const val USER_NOTIFICATION_CLAIM = 88
    const val USER_NOTIFICATION_CLAIM_ALL = 89
    const val USER_TASK_DATA = 90
    const val USER_TASK_COMPLETE = 91
    const val PROFILE_MEDAL = 92
    const val USER_PROFILE_MEDAL = 93
    const val USER_MEDAL_CALCULATE = 94
    const val PROFILE_GALLERY = 95
    const val USER_FYP_BOOKED = 96
    const val USER_FYP_DELETE = 97
    const val MANRA_LIST = 98
    const val MANRA_DETAIL = 99
    const val MANRA_CHAPTER_LIST = 100
    const val MANRA_CHAPTER_PLAY = 101
    const val MANRA_CHAPTER_CHOOSE = 102
    const val MANRA_LIKE = 103
    const val MANRA_PROGRESS = 104
    const val MANRA_PROGRESS_SAVE = 105
    const val MANRA_CHAPTER_FINISH = 106
    const val BATTLE_INFO = 107
    const val BATTLE_RANK_LIST = 108
    const val BATTLE_HISTORY = 109
    const val BATTLE_POKEMON_LIST = 110
    const val PROFILE_POKEMON = 111
    const val PROFILE_WAIFU = 112
    const val USER_BAG_POKEMON_REV = 113
    const val USER_BAG_USE = 114
    const val USER_BAG_EVO = 115
    const val USER_LOVE_LOPING = 116
    const val USER_LOVE_LOPERS = 117

    init {
        System.loadLibrary("animexcore")
    }

    external fun secret(id: Int): String

    external fun endpoint(
        op: Int,
        arg: String,
    ): String

    external fun isVolatile(path: String): Boolean

    external fun isAuthPath(path: String): Boolean

    external fun isPrivatePath(path: String): Boolean

    external fun exploreTarget(kind: String): Array<String>

    external fun searchPlan(): Array<String>

    external fun scheduleDays(): Array<String>

    fun path(
        op: Int,
        arg: String = "",
    ): String = endpoint(op, arg)
}
