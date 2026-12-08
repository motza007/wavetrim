package com.pmdeveloper.wavetrim;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import com.android.billingclient.api.*;
import java.util.Collections;
import java.util.List;

public class ProEntitlementManager implements PurchasesUpdatedListener {
    public static final String SKU_PRO_LIFETIME = "wavetrim_pro_lifetime";
    private static final String PREFS = "wavetrim_pro";
    private static final String KEY_IS_PRO = "is_pro";
    private static final String KEY_PASS_UNTIL = "pro_pass_until";
    public interface Callback { void onStateChanged(boolean isPro, String priceLabel, String statusMessage); }

    private final SharedPreferences prefs;
    private final BillingClient billingClient;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Callback callback;
    private ProductDetails cachedDetails;
    private String localizedPrice = "";

    public ProEntitlementManager(Context context, Callback cb) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.callback = cb;
        this.billingClient = BillingClient.newBuilder(context.getApplicationContext())
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build();
        startConnection();
    }
    public boolean isPro() { return prefs.getBoolean(KEY_IS_PRO, false); }
    public boolean hasProAccess() { return isPro() || System.currentTimeMillis() < prefs.getLong(KEY_PASS_UNTIL, 0L); }
    public void grant24hPass() { prefs.edit().putLong(KEY_PASS_UNTIL, System.currentTimeMillis() + 86400000L).apply(); }
    public String getPriceLabel(boolean thai) { return !localizedPrice.isEmpty() ? localizedPrice : (thai ? "฿49" : "$1.49"); }
    private void setProCached(boolean pro) { prefs.edit().putBoolean(KEY_IS_PRO, pro).apply(); }

    public void startConnection() {
        if (billingClient.isReady()) { queryDetails(); restorePurchases(false); return; }
        billingClient.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(BillingResult res) {
                if (res.getResponseCode() == BillingClient.BillingResponseCode.OK) { queryDetails(); restorePurchases(false); }
            }
            @Override public void onBillingServiceDisconnected() {}
        });
    }
    private void queryDetails() {
        QueryProductDetailsParams params = QueryProductDetailsParams.newBuilder().setProductList(
            Collections.singletonList(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(SKU_PRO_LIFETIME).setProductType(BillingClient.ProductType.INAPP).build())).build();
        billingClient.queryProductDetailsAsync(params, (br, res) -> {
            if (br.getResponseCode() == BillingClient.BillingResponseCode.OK && res != null) {
                List<ProductDetails> list = res.getProductDetailsList();
                if (list != null && !list.isEmpty()) {
                    cachedDetails = list.get(0);
                    ProductDetails.OneTimePurchaseOfferDetails off = cachedDetails.getOneTimePurchaseOfferDetails();
                    if (off != null && off.getFormattedPrice() != null) localizedPrice = off.getFormattedPrice();
                    notifyCb(null);
                }
            }
        });
    }
    public void launchPurchaseFlow(Activity act, boolean thai) {
        if (!billingClient.isReady() || cachedDetails == null) {
            startConnection();
            notifyCb(thai ? "กำลังเชื่อมต่อ Google Play โปรดลองอีกครั้ง" : "Connecting to Google Play, please retry.");
            return;
        }
        billingClient.launchBillingFlow(act, BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(Collections.singletonList(
                BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(cachedDetails).build())).build());
    }
    public void restorePurchases(boolean notifyIfNone) {
        if (!billingClient.isReady()) { if (notifyIfNone) notifyCb("Google Play unavailable"); return; }
        billingClient.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
            (br, purchases) -> {
                boolean found = false;
                if (br.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
                    for (Purchase p : purchases) {
                        if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED && p.getProducts().contains(SKU_PRO_LIFETIME)) {
                            found = true; acknowledge(p);
                        }
                    }
                }
                if (found) { setProCached(true); notifyCb("WaveTrim Pro restored"); }
                else if (notifyIfNone) notifyCb("No prior Pro purchase found");
            });
    }
    private void acknowledge(Purchase p) {
        if (!p.isAcknowledged()) billingClient.acknowledgePurchase(
            AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.getPurchaseToken()).build(), r -> {});
    }
    @Override public void onPurchasesUpdated(BillingResult br, List<Purchase> purchases) {
        if (br.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (Purchase p : purchases) {
                if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED && p.getProducts().contains(SKU_PRO_LIFETIME)) {
                    acknowledge(p); setProCached(true); notifyCb("WaveTrim Pro unlocked");
                }
            }
        }
    }
    private void notifyCb(String msg) { if (callback != null) mainHandler.post(() -> callback.onStateChanged(isPro(), localizedPrice, msg)); }
    public void destroy() { callback = null; billingClient.endConnection(); }
}
