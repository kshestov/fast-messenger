package dev.meloda.fast.network.service.polls

import dev.meloda.fast.common.AppConstants

object PollsUrls {

    const val GET_BY_ID = "${AppConstants.URL_API}/polls.getById"
    const val ADD_VOTE = "${AppConstants.URL_API}/polls.addVote"
    const val DELETE_VOTE = "${AppConstants.URL_API}/polls.deleteVote"
}
