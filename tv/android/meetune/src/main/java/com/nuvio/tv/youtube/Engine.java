package com.nuvio.tv.youtube;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.youtubeapi.browse.v2.BrowseService2;
import com.liskovsoft.youtubeapi.common.helpers.AppClient;
import com.liskovsoft.youtubeapi.service.YouTubeMediaItemService;
import com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService;

/** What only the engine's own classes do (the phone app's: MediaServiceCore) */
public final class Engine {
    private Engine() {
    }

    /** A playlist's page by its id. Blocking. */
    public static MediaGroup playlist(String id) {
        return new BrowseService2().getGridChannel("VL" + id, null);
    }

    /** The links kept for the last videos are dropped */
    public static void forgetLinks() {
        YouTubeMediaItemService.instance().invalidateCache();
    }

    /** The next link is asked as the engine's first kind of device again */
    public static void resetClient() {
        VideoInfoService.instance().resetInfoType();
    }

    /** The User-Agent the video's links were asked with, which they want back (null: not known) */
    public static String userAgent(String videoId) {
        AppClient client = VideoInfoService.instance().servedClient(videoId);
        return client != null ? client.getUserAgent() : null;
    }
}
