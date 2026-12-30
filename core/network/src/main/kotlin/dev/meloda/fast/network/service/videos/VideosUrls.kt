package dev.meloda.fast.network.service.videos

import dev.meloda.fast.common.AppConstants

object VideosUrls {

    const val SAVE = "${AppConstants.URL_API}/video.save"
    const val GET_VIDEO_MESSAGE_UPLOAD_INFO =
        "${AppConstants.URL_API}/video.getVideoMessageUploadInfo"
    const val GET_VIDEO_MESSAGE_SHAPES = "${AppConstants.URL_API}/messages.getVideoMessageShapes"
}
