package com.onodyex.campuslogin;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;

import java.net.Inet4Address;

/**
 * 网络选择。
 *
 * 校园门户是内网地址（10.x）。手机同时开着移动数据时，系统会把「默认网络」算成流量，
 * 没有绑定网络的 socket 就会被路由到流量上，内网地址发不出去 —— 表现就是「明明连着 Wi-Fi，
 * 一打开 App 却提示连不上认证服务器」。
 *
 * 解决办法：找出已连接的 Wi-Fi 网络，用 Network.openConnection() 把认证请求绑到它上面，
 * 这样不管默认网络是流量还是 Wi-Fi，请求都从 Wi-Fi 出去。
 */
public final class Net {

    private Net() {
    }

    /** 当前网络状况快照。 */
    public static final class State {
        /** 已连接、并且已经拿到 IPv4 地址的 Wi-Fi；没有则为 null。 */
        public final Network wifi;
        /** 有 Wi-Fi 连接（可能还在获取地址）。 */
        public final boolean wifiLinked;
        /** 系统默认网络是移动数据。 */
        public final boolean mobileDefault;

        State(Network wifi, boolean wifiLinked, boolean mobileDefault) {
            this.wifi = wifi;
            this.wifiLinked = wifiLinked;
            this.mobileDefault = mobileDefault;
        }

        /** 给界面显示的一句话说明。 */
        public String label() {
            if (wifi != null) {
                return mobileDefault ? "Wi-Fi（流量也开着，认证已绑定到 Wi-Fi）" : "Wi-Fi";
            }
            if (wifiLinked) {
                return "Wi-Fi 正在获取地址…";
            }
            return mobileDefault ? "移动数据（没有连 Wi-Fi）" : "没有可用网络";
        }

        /** 因为流量抢了默认路由，认证请求需要特殊处理。 */
        public boolean needsWifiBinding() {
            return mobileDefault;
        }
    }

    public static State inspect(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(
                Context.CONNECTIVITY_SERVICE);
        if (cm == null) {
            return new State(null, false, false);
        }

        Network active = null;
        boolean mobileDefault = false;
        try {
            active = cm.getActiveNetwork();
            NetworkCapabilities caps = active == null ? null : cm.getNetworkCapabilities(active);
            mobileDefault = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
        } catch (Exception ignored) {
        }

        Network wifi = null;
        boolean linked = false;
        try {
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    continue;
                }
                linked = true;
                if (!hasIpv4(cm.getLinkProperties(n))) {
                    continue;
                }
                // 默认网络本身就是 Wi-Fi 时优先用它，否则用第一个拿到 IPv4 的 Wi-Fi
                if (wifi == null) {
                    wifi = n;
                }
                if (n.equals(active)) {
                    wifi = n;
                    break;
                }
            }
        } catch (Exception ignored) {
        }
        return new State(wifi, linked, mobileDefault);
    }

    /**
     * 等 Wi-Fi 就绪（刚打开 Wi-Fi 开关时地址要几百毫秒才下来）。只能在后台线程调用。
     *
     * @return 可用的 Wi-Fi 网络，超时返回 null
     */
    public static Network waitForWifi(Context context, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (true) {
            Network wifi = inspect(context).wifi;
            if (wifi != null) {
                return wifi;
            }
            if (System.currentTimeMillis() >= deadline) {
                return null;
            }
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
    }

    /**
     * 登录成功后提示系统重新检测这个 Wi-Fi 的连通性，让手机尽快把默认网络从流量切回来。
     * 普通应用调用可能被系统忽略（不同厂商策略不同），失败就算了。
     */
    public static void hintRevalidate(Context context, Network wifi) {
        if (wifi == null) {
            return;
        }
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(
                    Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                cm.reportNetworkConnectivity(wifi, true);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean hasIpv4(LinkProperties lp) {
        if (lp == null) {
            return false;
        }
        for (LinkAddress la : lp.getLinkAddresses()) {
            if (la.getAddress() instanceof Inet4Address
                    && !la.getAddress().isLinkLocalAddress()) {
                return true;
            }
        }
        return false;
    }
}
