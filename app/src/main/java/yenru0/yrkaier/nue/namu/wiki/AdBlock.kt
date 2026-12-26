package yenru0.yrkaier.nue.namu.wiki

object AdBlock {
    private val domains = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "googletagservices.com", "adtrafficquality.google",
        "fundingchoicesmessages.google.com", "googletagmanager.com", "google-analytics.com",
        "vntsm.com", "venatusmedia.com", "venatus.com", "script.ac", "affec.tv", "privacymanager.io", "hyth.io", "ccgateway.net",
        "clean.gg", "liadm.com", "id5-sync.com", "id5-tech.io", "crwdcntrl.net", "adsrvr.org", "rubiconproject.com",
        "criteo.com", "criteo.net", "adnxs.com", "amazon-adsystem.com", "pubmatic.com", "openx.net", "casalemedia.com",
        "taboola.com", "outbrain.com", "smartadserver.com", "sharethrough.com", "triplelift.com", "3lift.com", "teads.tv",
        "sonobi.com", "sovrn.com", "lijit.com", "bidswitch.net", "indexww.com", "gumgum.com", "yieldmo.com", "33across.com",
        "moatads.com", "doubleverify.com", "adsafeprotected.com", "scorecardresearch.com", "quantserve.com", "confiant-integrations.net",
        "analytics.yahoo.com", "ads.yahoo.com", "adform.net", "media.net", "rlcdn.com", "vidazoo.com", "unrulymedia.com",
        "dable.io", "mobon.net", "adpopcorn.com", "realclick.co.kr", "ad.daum.net", "adcreative.naver.com", "adfit.kakao.com", "ad-stir.com",
    )

    fun blocks(host: String?): Boolean {
        var name = host?.lowercase() ?: return false
        while (true) {
            if (name in domains) return true
            name = name.substringAfter('.', "")
            if (name.isEmpty()) return false
        }
    }
}
