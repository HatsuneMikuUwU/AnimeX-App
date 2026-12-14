#pragma once

#include <string>
#include <vector>

namespace animex {

enum SecretKind {
  SECRET_MY_ANIME_LIST = 0,
  SECRET_ANILIST = 1,
  SECRET_API_GATE = 2,
};

enum EndpointOperation {
  GATE_SETUP = 0,
  HOME_LIST = 1,
  HOME_SECTION = 2,
  HOME_NEW_EPISODE = 3,
  SCHEDULE = 4,
  EXPLORE_MOVIE = 5,
  FIND = 6,
  DETAIL = 7,
  EPISODE_LIST = 8,
  TRAILER_MOVIE = 9,
  TRAILER_GLOBAL = 10,
  STREAM = 11,
  EXPLORE_DATA = 12,
  EXPLORE_GENRE = 13,
  EXPLORE_YEAR = 14,
  AUTH_LOGIN = 15,
  USER_PROFILE = 16,
  DISCUSSION_LIST = 17,
  DISCUSSION_POST = 18,
  DISCUSSION_DELETE = 19,
  DISCUSSION_EDIT = 20,
  DISCUSSION_REPORT = 21,
  COMMENT_LIST = 22,
  COMMENT_POST = 23,
  COMMENT_DELETE = 24,
  COMMENT_EDIT = 25,
  COMMENT_REPORT = 26,
  COMMENT_ACTION = 27,
  REPLY_LIST = 28,
  REPLY_POST = 29,
  HOME_CUPLIX = 30,
  FOR_YOU_PAGE_SCROLL = 31,
  FOR_YOU_PAGE_VIEW = 32,
  FOR_YOU_PAGE_LIKE = 33,
  FOR_YOU_PAGE_SERVER = 34,
  FOR_YOU_PAGE_COMMENT_LIST = 35,
  FOR_YOU_PAGE_COMMENT_POST = 36,
  FOR_YOU_PAGE_COMMENT_DELETE = 37,
  FOR_YOU_PAGE_COMMENT_EDIT = 38,
  FOR_YOU_PAGE_COMMENT_REPORT = 39,
  AUTH_GUEST = 40,
  AUTH_REFRESH = 41,
  AUTH_LOGOUT = 42,
  MOVIE_POSTER_LIST = 43,
  MOVIE_POSTER_ACTION = 44,
  MOVIE_POSTER_REPORT = 45,
  MOVIE_POSTER_DELETE = 46,
  MOVIE_POSTER_UPLOAD = 47,
  MOVIE_COVER_LIST = 48,
  MOVIE_COVER_ACTION = 49,
  MOVIE_COVER_REPORT = 50,
  MOVIE_COVER_DELETE = 51,
  MOVIE_COVER_UPLOAD = 52,
  USER_FAVORITE_DO = 53,
  USER_FAVORITE_UN = 54,
  USER_FAVORITE_MOVIE = 55,
  USER_PROFILE_USERNAME = 56,
  USER_PROFILE_EMAIL = 57,
  USER_PROFILE_PASSWORD = 58,
  USER_FAVORITE_SHARE = 59,
  USER_HISTORY_MOVIE = 60,
  USER_HISTORY_DO = 61,
  USER_HISTORY_EPISODE = 62,
  USER_HISTORY_REMOVE = 63,
  PROFILE_OTHER = 64,
  PROFILE_MOVIE = 65,
  USER_PROFILE_LIKE = 66,
  USER_PROFILE_VIEW = 67,
  USER_REPORT_DO = 68,
  EPISODE_REPORT = 69,
  REPLY_ACTION = 70,
  REPLY_EDIT = 71,
  REPLY_DELETE = 72,
  REPLY_REPORT = 73,
  MOVIE_FYP_LIST = 74,
  USER_FYP_BOOKED = 75,
  USER_FYP_SAVE = 76,
  USER_FYP_DELETE = 77,
  MOVIE_CONTRIBUTOR_LIST = 78,
  USER_MOVIE_EDIT = 79,
  CHAT_DATA = 80,
  CHAT_SEND = 81,
  CHAT_EDIT = 82,
  CHAT_DELETE = 83,
  CHAT_REPORT = 84,
};

std::string decodeSecret(const char *maskedHexText);

std::string sanitizePathSegment(const std::string &raw);

std::string buildEndpointPath(int operation, const std::string &argument);

bool isVolatilePath(const std::string &path);

bool isAuthPath(const std::string &path);

bool isPrivatePath(const std::string &path);

std::vector<std::string> exploreTargetFor(const std::string &kind);

std::vector<std::string> buildSearchPlan();

std::vector<std::string> scheduleDayNames();

void secureZeroString(std::string &text);

}
