#include "animex_core.h"

#include <cctype>
#include <cstddef>
#include <utility>

namespace animex {
namespace {

constexpr unsigned char obfuscationByteAt(std::size_t index) {
  return static_cast<unsigned char>(0x5A ^ ((index * 7 + 3) & 0xFF));
}

template <std::size_t LiteralSize> struct ObfuscatedText {
  char obfuscatedCharacters[LiteralSize]{};

  constexpr explicit ObfuscatedText(const char (&literal)[LiteralSize]) {
    for (std::size_t index = 0; index < LiteralSize; ++index) {
      obfuscatedCharacters[index] =
          static_cast<char>(literal[index] ^ obfuscationByteAt(index));
    }
  }

  std::string reveal() const {
    std::string revealedText;
    revealedText.reserve(LiteralSize);
    for (std::size_t index = 0; index + 1 < LiteralSize; ++index) {
      revealedText.push_back(static_cast<char>(obfuscatedCharacters[index] ^
                                               obfuscationByteAt(index)));
    }
    return revealedText;
  }
};

#define OBFUSCATED_TEXT(literal)                                               \
  ([]() -> std::string {                                                       \
    static constexpr ObfuscatedText<sizeof(literal)> obfuscatedText(literal);  \
    return obfuscatedText.reveal();                                            \
  }())

std::string secretMaskingKey() { return OBFUSCATED_TEXT("com.uwu.animex:v1"); }

int hexDigitToNumber(char character) {
  if (character >= '0' && character <= '9')
    return character - '0';
  if (character >= 'a' && character <= 'f')
    return character - 'a' + 10;
  if (character >= 'A' && character <= 'F')
    return character - 'A' + 10;
  return -1;
}

std::string toLowerText(const std::string &text) {
  std::string lowerText;
  lowerText.reserve(text.size());
  for (char character : text) {
    lowerText.push_back(
        static_cast<char>(std::tolower(static_cast<unsigned char>(character))));
  }
  return lowerText;
}

bool tryDecodeHexByte(char highCharacter, char lowCharacter,
                      unsigned char &decodedByte) {
  const int highNibble = hexDigitToNumber(highCharacter);
  const int lowNibble = hexDigitToNumber(lowCharacter);
  if (highNibble < 0 || lowNibble < 0)
    return false;
  decodedByte = static_cast<unsigned char>((highNibble << 4) | lowNibble);
  return true;
}

std::vector<std::string> makeExploreTarget(const std::string &path,
                                           const std::string &parameterName,
                                           bool usesPagination) {
  return {path, parameterName, usesPagination ? "1" : "0"};
}

std::string makeSearchStep(const std::string &path,
                           const std::string &parameterName,
                           bool usesPagination) {
  return path + "|" + parameterName + "|" + (usesPagination ? "1" : "0");
}

} // namespace

void secureZeroString(std::string &text) {
  if (text.empty())
    return;
  volatile char *ptr = &text[0];
  for (std::size_t i = 0; i < text.size(); ++i) {
    ptr[i] = '\0';
  }
  text.clear();
}

std::string sanitizePathSegment(const std::string &raw) {
  std::size_t start = 0;
  std::size_t end = raw.size();
  while (start < end && std::isspace(static_cast<unsigned char>(raw[start]))) {
    ++start;
  }
  while (end > start &&
         std::isspace(static_cast<unsigned char>(raw[end - 1]))) {
    --end;
  }
  if (start >= end) {
    return "";
  }
  std::string cleaned;
  cleaned.reserve(end - start);
  for (std::size_t i = start; i < end; ++i) {
    const char ch = raw[i];
    const unsigned char uch = static_cast<unsigned char>(ch);
    if (std::isalnum(uch) || ch == '_' || ch == '-' || ch == '.') {
      cleaned.push_back(ch);
    } else {
      return "";
    }
  }
  if (cleaned == "." || cleaned.find("..") != std::string::npos) {
    return "";
  }
  return cleaned;
}

std::string decodeSecret(const char *maskedHexText) {
  const std::string hexText = maskedHexText ? maskedHexText : "";
  if (hexText.empty() || hexText.size() % 2 != 0)
    return "";

  std::string maskingKey = secretMaskingKey();
  if (maskingKey.empty())
    return "";
  std::string decodedSecret(hexText.size() / 2, '\0');

  for (std::size_t index = 0; index < decodedSecret.size(); ++index) {
    unsigned char maskedByte = 0;
    if (!tryDecodeHexByte(hexText[index * 2], hexText[index * 2 + 1],
                          maskedByte)) {
      secureZeroString(maskingKey);
      secureZeroString(decodedSecret);
      return "";
    }

    const unsigned char keyByte =
        static_cast<unsigned char>(maskingKey[index % maskingKey.size()]);
    decodedSecret[index] = static_cast<char>(maskedByte ^ keyByte);
  }
  secureZeroString(maskingKey);
  return decodedSecret;
}

std::string buildEndpointPath(int operation, const std::string &argument) {
  const std::string safeArg = sanitizePathSegment(argument);
  const bool invalidArg = !argument.empty() && safeArg.empty();
  switch (operation) {
  case GATE_SETUP:
    return OBFUSCATED_TEXT("data/setup/data");
  case HOME_LIST:
    return OBFUSCATED_TEXT("data/home/list");
  case HOME_SECTION:
    return invalidArg ? "" : OBFUSCATED_TEXT("3/2/home/") + safeArg;
  case HOME_NEW_EPISODE:
    return OBFUSCATED_TEXT("data/home/list_new_episode");
  case SCHEDULE:
    return OBFUSCATED_TEXT("3/2/schedule/data");
  case EXPLORE_MOVIE:
    return OBFUSCATED_TEXT("3/2/explore/movie");
  case FIND:
    return OBFUSCATED_TEXT("data/movie/find");
  case DETAIL:
    return invalidArg ? "" : OBFUSCATED_TEXT("3/2/movie/detail/") + safeArg;
  case EPISODE_LIST:
    return invalidArg ? "" : OBFUSCATED_TEXT("3/2/movie/episode/") + safeArg;
  case TRAILER_MOVIE:
    return OBFUSCATED_TEXT("data/movie/trailer/list");
  case TRAILER_GLOBAL:
    return OBFUSCATED_TEXT("data/trailer/list");
  case STREAM:
    return invalidArg ? ""
                      : OBFUSCATED_TEXT("3/2/episode/streamnew/") + safeArg;
  case EXPLORE_DATA:
    return OBFUSCATED_TEXT("3/2/explore/data");
  case EXPLORE_GENRE:
    return OBFUSCATED_TEXT("3/2/explore/genre");
  case EXPLORE_YEAR:
    return OBFUSCATED_TEXT("3/2/explore/year");
  case AUTH_LOGIN:
    return OBFUSCATED_TEXT("auth/login");
  case AUTH_GUEST:
    return OBFUSCATED_TEXT("auth/guest");
  case AUTH_REFRESH:
    return OBFUSCATED_TEXT("auth/refresh");
  case AUTH_LOGOUT:
    return OBFUSCATED_TEXT("auth/logout");
  case USER_PROFILE:
    return OBFUSCATED_TEXT("3/2/user/profile/data");

  case DISCUSSION_LIST:
    return OBFUSCATED_TEXT("data/movie/discussion/list");
  case DISCUSSION_POST:
    return OBFUSCATED_TEXT("data/movie/discussion/do");
  case DISCUSSION_DELETE:
    return OBFUSCATED_TEXT("data/movie/discussion/delete");
  case DISCUSSION_EDIT:
    return OBFUSCATED_TEXT("data/movie/discussion/edit_do");
  case DISCUSSION_REPORT:
    return OBFUSCATED_TEXT("data/movie/discussion/report");

  case COMMENT_LIST:
    return OBFUSCATED_TEXT("3/2/comment/data");
  case COMMENT_POST:
    return OBFUSCATED_TEXT("3/2/comment/do");
  case COMMENT_DELETE:
    return OBFUSCATED_TEXT("3/2/comment/delete");
  case COMMENT_EDIT:
    return OBFUSCATED_TEXT("3/2/comment/edit_do");
  case COMMENT_REPORT:
    return OBFUSCATED_TEXT("3/2/comment/report");
  case COMMENT_ACTION:
    return OBFUSCATED_TEXT("3/2/comment/action");

  case REPLY_LIST:
    return OBFUSCATED_TEXT("data/comment_replay/data");
  case REPLY_POST:
    return OBFUSCATED_TEXT("data/comment_replay/do");

  case HOME_CUPLIX:
    return OBFUSCATED_TEXT("data/home/fyp");
  case FOR_YOU_PAGE_SCROLL:
    return OBFUSCATED_TEXT("data/fyp2/list_scroll");
  case FOR_YOU_PAGE_VIEW:
    return OBFUSCATED_TEXT("data/fyp/view");
  case FOR_YOU_PAGE_LIKE:
    return OBFUSCATED_TEXT("data/user/fyp/like");
  case FOR_YOU_PAGE_SERVER:
    return OBFUSCATED_TEXT("data/fyp/server");
  case FOR_YOU_PAGE_COMMENT_LIST:
  case FOR_YOU_PAGE_COMMENT_POST:
    return OBFUSCATED_TEXT("data/fyp/comment");
  case FOR_YOU_PAGE_COMMENT_DELETE:
    return OBFUSCATED_TEXT("data/fyp/delete_comment");
  case FOR_YOU_PAGE_COMMENT_EDIT:
    return OBFUSCATED_TEXT("data/fyp/edit_comment");
  case FOR_YOU_PAGE_COMMENT_REPORT:
    return OBFUSCATED_TEXT("data/fyp/comment_report");

  case MOVIE_POSTER_LIST:
    return OBFUSCATED_TEXT("3/2/movie_poster/data");
  case MOVIE_POSTER_ACTION:
    return OBFUSCATED_TEXT("3/2/movie_poster/action");
  case MOVIE_POSTER_REPORT:
    return OBFUSCATED_TEXT("3/2/movie_poster/report");
  case MOVIE_POSTER_DELETE:
    return OBFUSCATED_TEXT("3/2/movie_poster/delete");
  case MOVIE_POSTER_UPLOAD:
    return OBFUSCATED_TEXT("3/2/movie_poster/do");

  case MOVIE_COVER_LIST:
    return OBFUSCATED_TEXT("3/2/movie_cover/data");
  case MOVIE_COVER_ACTION:
    return OBFUSCATED_TEXT("3/2/movie_cover/action");
  case MOVIE_COVER_REPORT:
    return OBFUSCATED_TEXT("3/2/movie_cover/report");
  case MOVIE_COVER_DELETE:
    return OBFUSCATED_TEXT("3/2/movie_cover/delete");
  case MOVIE_COVER_UPLOAD:
    return OBFUSCATED_TEXT("3/2/movie_cover/do");

  case USER_FAVORITE_DO:
    return OBFUSCATED_TEXT("3/2/user/favorite/do");
  case USER_FAVORITE_UN:
    return OBFUSCATED_TEXT("3/2/user/favorite/un");
  case USER_FAVORITE_MOVIE:
    return OBFUSCATED_TEXT("3/2/user/favorite/movie");
  case USER_PROFILE_USERNAME:
    return OBFUSCATED_TEXT("3/2/user/profile/username");
  case USER_PROFILE_EMAIL:
    return OBFUSCATED_TEXT("3/2/user/profile/email");
  case USER_PROFILE_PASSWORD:
    return OBFUSCATED_TEXT("3/2/user/profile/password");
  case USER_FAVORITE_SHARE:
    return OBFUSCATED_TEXT("3/2/user/favorite/share");
  case USER_HISTORY_MOVIE:
    return OBFUSCATED_TEXT("3/2/user/history/movie");
  case USER_HISTORY_DO:
    return OBFUSCATED_TEXT("3/2/user/history/do");
  case USER_HISTORY_EPISODE:
    return OBFUSCATED_TEXT("3/2/user/history/episode");
  case USER_HISTORY_REMOVE:
    return OBFUSCATED_TEXT("3/2/user/history/remove");
  case PROFILE_OTHER:
    return OBFUSCATED_TEXT("3/2/profile/other");
  case PROFILE_MOVIE:
    return OBFUSCATED_TEXT("3/2/profile/movie");
  case USER_PROFILE_LIKE:
    return OBFUSCATED_TEXT("3/2/user/profile/like");
  case USER_PROFILE_VIEW:
    return OBFUSCATED_TEXT("3/2/user/profile/view");
  case USER_REPORT_DO:
    return OBFUSCATED_TEXT("data/user/report/do");
  case EPISODE_REPORT:
    return OBFUSCATED_TEXT("3/2/episode/report");
  case REPLY_ACTION:
    return OBFUSCATED_TEXT("data/comment_replay/action");
  case REPLY_EDIT:
    return OBFUSCATED_TEXT("data/comment_replay/edit_do");
  case REPLY_DELETE:
    return OBFUSCATED_TEXT("data/comment_replay/delete");
  case REPLY_REPORT:
    return OBFUSCATED_TEXT("data/comment_replay/report");
  case MOVIE_FYP_LIST:
    return OBFUSCATED_TEXT("data/movie/fyp/list_new");
  case USER_FYP_BOOKED:
    return OBFUSCATED_TEXT("data/user/fyp/booked");
  case USER_FYP_SAVE:
    return OBFUSCATED_TEXT("data/user/fyp/save");
  case USER_FYP_DELETE:
    return OBFUSCATED_TEXT("data/user/fyp/delete");
  case MOVIE_CONTRIBUTOR_LIST:
    return OBFUSCATED_TEXT("data/movie/contributor/list");
  case USER_MOVIE_EDIT:
    return OBFUSCATED_TEXT("data/user/movie_user_edit");
  case CHAT_DATA:
    return OBFUSCATED_TEXT("3/2/chat/data");
  case CHAT_SEND:
    return OBFUSCATED_TEXT("3/2/chat/do");
  case CHAT_EDIT:
    return OBFUSCATED_TEXT("3/2/chat/edit_do");
  case CHAT_DELETE:
    return OBFUSCATED_TEXT("3/2/chat/delete");
  case CHAT_REPORT:
    return OBFUSCATED_TEXT("3/2/chat/report");
  case USER_NOTIFICATION_LIST:
    return OBFUSCATED_TEXT("data/user/notification/list");
  case USER_NOTIFICATION_CLAIM:
    return OBFUSCATED_TEXT("data/user/notification/claim");
  case USER_NOTIFICATION_CLAIM_ALL:
    return OBFUSCATED_TEXT("data/user/notification/claim_all");
  case TV_STATE:
    return OBFUSCATED_TEXT("data/tv/state");
  case TV_PLAYBACK:
    return OBFUSCATED_TEXT("data/tv/playback");
  case REALTIME_WS_URL:
    return OBFUSCATED_TEXT("wss://alpha-realtime.animein.net/");
  case AUTH_REGISTER:
    return OBFUSCATED_TEXT("auth/register");
  case AUTH_FORGET:
    return OBFUSCATED_TEXT("auth/forget");
  case AUTH_LOGOUT_ALL:
    return OBFUSCATED_TEXT("auth/logout_all");
  case MOVIE_STREAM_USE_SERVER_USER:
    return OBFUSCATED_TEXT("data/movie/stream/use_server_user");
  case USER_WAIFU:
    return OBFUSCATED_TEXT("data/user/waifu");
  case USER_WAIFU_UPDATE:
    return OBFUSCATED_TEXT("data/user/waifu/update");
  case PROFILE_WAIFU:
    return OBFUSCATED_TEXT("data/profile/waifu");
  case EXPLORE_MANRA_NPC:
    return OBFUSCATED_TEXT("3/2/explore/manra_npc");
  case MANRA_NPC_TALK_INIT:
    return OBFUSCATED_TEXT("data/manra/npc_talk/init");
  case MANRA_NPC_TALK_SEND:
    return OBFUSCATED_TEXT("data/manra/npc_talk/talk");
  case MANRA_NPC_TALK_CHOOSE:
    return OBFUSCATED_TEXT("data/manra/npc_talk/choose");
  case MANRA_LIST:
    return OBFUSCATED_TEXT("data/manra/list");
  case MANRA_DETAIL:
    return OBFUSCATED_TEXT("data/manra/detail");
  case MANRA_LIKE:
    return OBFUSCATED_TEXT("data/manra/like");
  case MANRA_PROGRESS:
    return OBFUSCATED_TEXT("data/manra/progress");
  case MANRA_PROGRESS_SAVE:
    return OBFUSCATED_TEXT("data/manra/progress/save");
  case MANRA_PROGRESS_CHAPTER_FINISH:
    return OBFUSCATED_TEXT("data/manra/progress/chapter_finish");
  case MANRA_PROGRESS_RESET:
    return OBFUSCATED_TEXT("data/manra/progress/reset");
  case MANRA_CHAPTER_PLAY:
    return OBFUSCATED_TEXT("data/manra/chapter/play");
  case MANRA_CHAPTER_CHOOSE:
    return OBFUSCATED_TEXT("data/manra/chapter/choose");
  case MANRA_CHAPTER_LIKE:
    return OBFUSCATED_TEXT("data/manra/chapter/like");
  case MANRA_CHAPTER_VIEW:
    return OBFUSCATED_TEXT("data/manra/chapter/view");
  case MANRA_CHAPTER_COMMENT:
    return OBFUSCATED_TEXT("data/manra/chapter/comment");
  case MANRA_CHAPTER_COMMENT_SEND:
    return OBFUSCATED_TEXT("data/manra/chapter/comment/send");
  case MANRA_CHAPTER_COMMENT_LIKE:
    return OBFUSCATED_TEXT("data/manra/chapter/comment/like");
  case MANRA_CHAPTER_COMMENT_DISLIKE:
    return OBFUSCATED_TEXT("data/manra/chapter/comment/dislike");
  case MANRA_CAST_PANEL:
    return OBFUSCATED_TEXT("data/manra/cast/panel");
  case MANRA_CAST_LIKE:
    return OBFUSCATED_TEXT("data/manra/cast/like");
  case MANRA_CAST_GALLERY:
    return OBFUSCATED_TEXT("data/manra/cast/gallery");
  case MANRA_CAST_GALLERY_UP:
    return OBFUSCATED_TEXT("data/manra/cast/gallery/up");
  case MANRA_CAST_GALLERY_UPLOAD:
    return OBFUSCATED_TEXT("data/manra/cast/gallery/upload");
  case MANRA_CAST_COMMENT:
    return OBFUSCATED_TEXT("data/manra/cast/comment");
  case MANRA_CAST_COMMENT_SEND:
    return OBFUSCATED_TEXT("data/manra/cast/comment/send");
  case MANRA_CAST_GIFT:
    return OBFUSCATED_TEXT("data/manra/cast/gift");
  case MANRA_CAST_GIFT_SEND:
    return OBFUSCATED_TEXT("data/manra/cast/gift/send");
  case TV_VOTE_MOVIES:
    return OBFUSCATED_TEXT("data/tv/vote/movies");
  case TV_VOTE_EPISODES:
    return OBFUSCATED_TEXT("data/tv/vote/episodes");
  case USER_FIND:
    return OBFUSCATED_TEXT("data/user/find");
  case PROFILE_GALLERY:
    return OBFUSCATED_TEXT("3/2/profile/gallery");
  case PROFILE_MEDAL:
    return OBFUSCATED_TEXT("3/2/profile/medal");
  case USER_PROFILE_MEDAL:
    return OBFUSCATED_TEXT("3/2/user/profile/medal");
  case USER_LOVE_LOPERS:
    return OBFUSCATED_TEXT("3/2/user/love/lopers");
  case USER_LOVE_LOPING:
    return OBFUSCATED_TEXT("3/2/user/love/loping");
  case USER_BAG_POKEMON:
    return OBFUSCATED_TEXT("3/2/user/bag/pokemon_rev");
  case USER_BAG_USE:
    return OBFUSCATED_TEXT("3/2/user/bag/use");
  case USER_BAG_EVO:
    return OBFUSCATED_TEXT("3/2/user/bag/evo");
  case USER_BATTLE_INFO:
    return OBFUSCATED_TEXT("data/user/battle/data/info");
  case USER_BATTLE_POKEMON_LIST:
    return OBFUSCATED_TEXT("data/user/battle/pokemon/list");
  case USER_BATTLE_SLOT_SAVE:
    return OBFUSCATED_TEXT("data/user/battle/data/slot_save");
  case USER_BATTLE_STATUS_UP:
    return OBFUSCATED_TEXT("data/user/battle/pokemon/status_up");
  case USER_BATTLE_STATUS_UPGRADE:
    return OBFUSCATED_TEXT("data/user/battle/pokemon/status_upgrade");
  case USER_BATTLE_STATUS_RESET:
    return OBFUSCATED_TEXT("data/user/battle/pokemon/status_reset");
  case USER_BATTLE_RANK_LIST:
    return OBFUSCATED_TEXT("3/2/user/battle/rank_list");
  case USER_BATTLE_HISTORY:
    return OBFUSCATED_TEXT("3/2/user/battle/history");
  case USER_BATTLE_BANNED_NOW:
    return OBFUSCATED_TEXT("data/user/battle/banned/info/now");
  case USER_BATTLE_BANNED_NEXT:
    return OBFUSCATED_TEXT("data/user/battle/banned/info/next");
  case USER_BATTLE_BANNED_LIST:
    return OBFUSCATED_TEXT("data/user/battle/banned/list");
  case USER_BATTLE_BANNED_DO:
    return OBFUSCATED_TEXT("data/user/battle/banned/do");
  case USER_BATTLE_REALTIME_RANK:
    return OBFUSCATED_TEXT("data/user/battle/realtime/rank");
  case USER_BATTLE_REALTIME_TRAINING:
    return OBFUSCATED_TEXT("data/user/battle/realtime/training");
  case USER_BATTLE_REALTIME_VS:
    return OBFUSCATED_TEXT("data/user/battle/realtime/vs");
  case USER_BATTLE_REALTIME_ROOM_INFO:
    return OBFUSCATED_TEXT("data/user/battle/realtime/room_info");
  case USER_BATTLE_SLIDER:
    return OBFUSCATED_TEXT("data/slider/list/battle");
  case USER_MEDAL_CALCULATE:
    return OBFUSCATED_TEXT("3/2/user/medal/calculate");
  case PROFILE_POKEMON:
    return OBFUSCATED_TEXT("data/profile/pokemon");
  case USER_REPORT_UN:
    return OBFUSCATED_TEXT("data/user/report/un");
  case USER_SHOP_POKEMON:
    return OBFUSCATED_TEXT("3/2/user/shop/pokemon");
  case USER_SHOP_BUY:
    return OBFUSCATED_TEXT("3/2/user/shop/buy");
  case USER_PROFILE_MONEY:
    return OBFUSCATED_TEXT("3/2/user/profile/money");
  case COIN_LIST:
    return OBFUSCATED_TEXT("data/coin/list");
  case TRANSACTION_EXTERNAL_CREATE:
    return OBFUSCATED_TEXT("transaction_external/create");

  default:
    return "";
  }
}

bool isVolatilePath(const std::string &path) {
  return path.find(OBFUSCATED_TEXT("streamnew")) != std::string::npos ||
         path.find(OBFUSCATED_TEXT("data/tv/")) != std::string::npos ||
         path.find(OBFUSCATED_TEXT("data/manra/npc_talk/")) !=
             std::string::npos ||
         path.find(OBFUSCATED_TEXT("data/manra/progress")) !=
             std::string::npos ||
         path.find(OBFUSCATED_TEXT("data/manra/chapter/")) !=
             std::string::npos ||
         path.find(OBFUSCATED_TEXT("data/manra/cast/")) != std::string::npos ||
         path.find(OBFUSCATED_TEXT("data/movie/stream/use_server_user")) !=
             std::string::npos;
}

namespace {

std::string stripLeadingSlashes(const std::string &path) {
  std::size_t start = 0;
  while (start < path.size() && path[start] == '/')
    ++start;
  return path.substr(start);
}

bool startsWithText(const std::string &text, const std::string &prefix) {
  return text.size() >= prefix.size() &&
         text.compare(0, prefix.size(), prefix) == 0;
}

} // namespace

bool isAuthPath(const std::string &path) {
  const std::string trimmed = stripLeadingSlashes(path);
  return trimmed == buildEndpointPath(AUTH_LOGIN, "") ||
         trimmed == buildEndpointPath(AUTH_GUEST, "") ||
         trimmed == buildEndpointPath(AUTH_REFRESH, "") ||
         trimmed == OBFUSCATED_TEXT("auth/google") ||
         trimmed == OBFUSCATED_TEXT("auth/token") ||
         trimmed == OBFUSCATED_TEXT("auth/register") ||
         trimmed == OBFUSCATED_TEXT("auth/forget");
}

bool isPrivatePath(const std::string &path) {
  const std::string trimmed = stripLeadingSlashes(path);
  return startsWithText(trimmed, OBFUSCATED_TEXT("data/tv/")) ||
         startsWithText(trimmed, OBFUSCATED_TEXT("3/2/user/")) ||
         startsWithText(trimmed, OBFUSCATED_TEXT("data/user/")) ||
         startsWithText(trimmed, OBFUSCATED_TEXT("3/2/admin/")) ||
         startsWithText(trimmed, OBFUSCATED_TEXT("data/admin/")) ||
         trimmed == OBFUSCATED_TEXT("data/community/home_playing") ||
         trimmed == OBFUSCATED_TEXT("data/community/home_bag") ||
         trimmed == OBFUSCATED_TEXT("3/2/episode/updater") ||
         startsWithText(trimmed, OBFUSCATED_TEXT("data/manra/npc_talk/")) ||
         startsWithText(trimmed, OBFUSCATED_TEXT("data/manra/progress")) ||
         startsWithText(trimmed, OBFUSCATED_TEXT("data/updater/")) ||
         startsWithText(trimmed, OBFUSCATED_TEXT("transaction_external/"));
}

std::vector<std::string> exploreTargetFor(const std::string &kind) {
  const std::string lowerKind = toLowerText(kind);

  if (lowerKind == "genre") {
    return makeExploreTarget(OBFUSCATED_TEXT("3/2/explore/movie_genre"),
                             OBFUSCATED_TEXT("id_genre"), false);
  }
  if (lowerKind == "type" || lowerKind == "tipe") {
    return makeExploreTarget(OBFUSCATED_TEXT("3/2/explore/movie_type"),
                             OBFUSCATED_TEXT("type"), false);
  }
  if (lowerKind == "studio") {
    return makeExploreTarget(OBFUSCATED_TEXT("3/2/explore/movie_studio"),
                             OBFUSCATED_TEXT("studio"), false);
  }
  if (lowerKind == "year" || lowerKind == "tahun") {
    return makeExploreTarget(OBFUSCATED_TEXT("3/2/explore/movie_year"),
                             OBFUSCATED_TEXT("year"), true);
  }
  return makeExploreTarget(buildEndpointPath(EXPLORE_MOVIE, ""),
                           OBFUSCATED_TEXT("keyword"), false);
}

std::vector<std::string> buildSearchPlan() {
  const std::string exploreMoviePath = buildEndpointPath(EXPLORE_MOVIE, "");
  const std::string findPath = buildEndpointPath(FIND, "");
  const std::string keywordParameter = OBFUSCATED_TEXT("keyword");

  std::vector<std::string> searchPlan;
  searchPlan.push_back(
      makeSearchStep(exploreMoviePath, keywordParameter, true));
  searchPlan.push_back(makeSearchStep(findPath, keywordParameter, false));

  const std::vector<std::string> fallbackParameterNames = {
      OBFUSCATED_TEXT("query"),  OBFUSCATED_TEXT("q"),
      OBFUSCATED_TEXT("search"), OBFUSCATED_TEXT("title"),
      OBFUSCATED_TEXT("name"),
  };
  for (const std::string &parameterName : fallbackParameterNames)
    searchPlan.push_back(makeSearchStep(exploreMoviePath, parameterName, true));
  return searchPlan;
}

std::vector<std::string> scheduleDayNames() {
  return {
      OBFUSCATED_TEXT("SENIN"),  OBFUSCATED_TEXT("SELASA"),
      OBFUSCATED_TEXT("RABU"),   OBFUSCATED_TEXT("KAMIS"),
      OBFUSCATED_TEXT("JUMAT"),  OBFUSCATED_TEXT("SABTU"),
      OBFUSCATED_TEXT("MINGGU"),
  };
}

} // namespace animex
