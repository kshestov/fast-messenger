package dev.meloda.fast.network.service.friends

import dev.meloda.fast.common.AppConstants

object FriendsUrls {

    const val GET = "${AppConstants.URL_API}/friends.get"
    const val GET_ONLINE = "${AppConstants.URL_API}/friends.getOnline"
    const val ADD = "${AppConstants.URL_API}/friends.add"
    const val DELETE = "${AppConstants.URL_API}/friends.delete"
}
