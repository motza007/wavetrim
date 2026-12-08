package com.pmdeveloper.wavetrim;
import android.app.Activity;
import android.content.Context;
import com.google.android.gms.ads.*;
import com.google.android.gms.ads.rewarded.*;
import com.google.android.ump.*;

public class AdMobRewardedManager {
    public static final String REWARDED_AD_UNIT_ID = "ca-app-pub-9345246520898076/8358271970";
    public interface RewardCallback { void onRewardGranted(); void onAdUnavailable(); }
    private final Context appContext;
    private RewardedAd rewardedAd;
    private boolean initialized, loading;

    public AdMobRewardedManager(Context ctx) { this.appContext = ctx.getApplicationContext(); }
    public void initAndRequestConsent(Activity activity) {
        if (initialized) { preload(); return; }
        ConsentRequestParameters params = new ConsentRequestParameters.Builder().build();
        UserMessagingPlatform.getConsentInformation(activity).requestConsentInfoUpdate(
            activity, params,
            () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, e -> initMobileAds()),
            e -> initMobileAds());
    }
    private void initMobileAds() {
        if (initialized) return;
        initialized = true;
        MobileAds.initialize(appContext, s -> preload());
    }
    public void preload() {
        if (rewardedAd != null || loading) return;
        loading = true;
        RewardedAd.load(appContext, REWARDED_AD_UNIT_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override public void onAdLoaded(RewardedAd ad) { rewardedAd = ad; loading = false; }
            @Override public void onAdFailedToLoad(LoadAdError e) { rewardedAd = null; loading = false; }
        });
    }
    public void showRewarded(Activity activity, RewardCallback callback) {
        if (rewardedAd == null) {
            preload();
            if (callback != null) callback.onAdUnavailable();
            return;
        }
        final boolean[] earned = {false};
        final boolean[] settled = {false};
        rewardedAd.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdDismissedFullScreenContent() {
                rewardedAd = null; preload();
                if (!earned[0] && !settled[0] && callback != null) { settled[0] = true; callback.onAdUnavailable(); }
            }
            @Override public void onAdFailedToShowFullScreenContent(AdError err) {
                rewardedAd = null; preload();
                if (!settled[0] && callback != null) { settled[0] = true; callback.onAdUnavailable(); }
            }
        });
        rewardedAd.show(activity, item -> {
            earned[0] = true;
            if (!settled[0] && callback != null) { settled[0] = true; callback.onRewardGranted(); }
        });
    }
}
