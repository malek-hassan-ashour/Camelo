package com.camelo.browser.privacy

object YouTubeAdAndSegmentScripts {

    /**
     * Injects CSS and a lightweight MutationObserver to collapse YouTube ad banners, promoted cards,
     * and auto-click skippable ad overlays when YouTube Ad Blocking is enabled.
     */
    const val YOUTUBE_AD_BLOCK_JS: String = """
        (function() {
            if (window.__cameloAdBlockInjected) return;
            window.__cameloAdBlockInjected = true;

            const style = document.createElement('style');
            style.id = 'camelo-yt-ad-block-style';
            style.textContent = `
                ytd-ad-slot-renderer,
                ytm-promoted-sparkles-web-renderer,
                ytm-promoted-video-renderer,
                ytd-promoted-sparkles-web-renderer,
                ytd-display-ad-renderer,
                ytd-companion-slot-renderer,
                #player-ads,
                .ytp-ad-overlay-container,
                .ytp-ad-text-overlay,
                ytm-companion-ad-renderer {
                    display: none !important;
                }
            `;
            (document.head || document.documentElement).appendChild(style);

            function sweepAds() {
                const skipBtn = document.querySelector('.ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern');
                if (skipBtn) {
                    skipBtn.click();
                }
                const video = document.querySelector('video');
                const adShowing = document.querySelector('.ad-showing');
                if (video && adShowing && isFinite(video.duration) && video.duration > 0) {
                    video.muted = true;
                    video.currentTime = video.duration;
                }
            }

            sweepAds();
            setInterval(sweepAds, 600);
        })();
    """

    /**
     * Monitors HTML5 video playback on YouTube or Duck Player embeds and communicates
     * video currentTime / duration and sponsored segment hints to Android via CameloSegmentBridge.
     */
    fun segmentMonitorJs(mode: String): String = """
        (function() {
            window.__cameloSegmentMode = "$mode";
            if (window.__cameloSegmentInterval) clearInterval(window.__cameloSegmentInterval);

            window.__cameloSeekTo = function(seconds) {
                const v = document.querySelector('video');
                if (v) {
                    v.currentTime = seconds;
                }
            };

            window.__cameloSegmentInterval = setInterval(function() {
                const v = document.querySelector('video');
                if (v && isFinite(v.duration) && v.duration > 15 && window.CameloBridge) {
                    window.CameloBridge.onVideoProgress(
                        Math.floor(v.currentTime),
                        Math.floor(v.duration)
                    );
                }
            }, 500);
        })();
    """
}
