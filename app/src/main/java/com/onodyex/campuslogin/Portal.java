package com.onodyex.campuslogin;

import android.net.Network;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.Random;

/**
 * Dr.COM ePortal 的本地认证接口：chkstatus / login / logout。
 * 参数顺序和门户 JS 一致（callback 必须第一）。
 *
 * 所有请求都传入一个 {@link Network}（通常是 Wi-Fi），这样即使系统默认网络是移动数据，
 * 请求也会从 Wi-Fi 网卡发出去，能到内网网关。
 */
public final class Portal {

    public static final String DEFAULT_IP = "10.200.251.3";
    private static final String UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    private Portal() {
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return "";
        }
    }

    /**
     * 把连接绑定到指定网络（传 null 则用系统默认网络）。
     * 这是解决「流量抢走默认路由，内网网关连不上」的关键。
     */
    private static HttpURLConnection open(Network network, String url) throws IOException {
        URL target = new URL(url);
        URLConnection raw = network == null
                ? target.openConnection()
                : network.openConnection(target);
        return (HttpURLConnection) raw;
    }

    private static String request(Network network, String url, String query) throws IOException {
        HttpURLConnection conn = open(network, url + "?" + query);
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Accept", "*/*");
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(8000);
        conn.setInstanceFollowRedirects(true);
        try {
            int code = conn.getResponseCode();
            InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                in.close();
            }
            return out.toString("UTF-8");
        } finally {
            conn.disconnect();
        }
    }

    private static JSONObject parse(String text) throws JSONException {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new JSONException("认证服务器返回内容无法识别");
        }
        return new JSONObject(text.substring(start, end + 1));
    }

    private static String rand() {
        return String.valueOf(500 + new Random().nextInt(9500));
    }

    public static JSONObject status(Network network, String ip) throws IOException, JSONException {
        String q = "callback=dr1003&jsVersion=4.1.3&lang=zh&v=" + rand();
        return parse(request(network, "http://" + ip + "/drcom/chkstatus", q));
    }

    public static JSONObject login(Network network, String ip, String account, String password)
            throws IOException, JSONException {
        StringBuilder sb = new StringBuilder();
        sb.append("callback=dr1003");
        sb.append("&DDDDD=").append(enc(account));
        sb.append("&upass=").append(enc(password));
        sb.append("&0MKKey=123456");
        sb.append("&R1=&R2=&R3=&R6=0&para=00&v6ip=");
        sb.append("&terminal_type=1");
        sb.append("&jsVersion=4.1.3&lang=zh&v=").append(rand());
        return parse(request(network, "http://" + ip + "/drcom/login", sb.toString()));
    }

    public static JSONObject logout(Network network, String ip) throws IOException, JSONException {
        String q = "callback=dr1003&jsVersion=4.1.3&lang=zh&v=" + rand();
        return parse(request(network, "http://" + ip + "/drcom/logout", q));
    }

    public static boolean isOnline(JSONObject o) {
        if (o == null) {
            return false;
        }
        Object v = o.opt("result");
        if (v == null) {
            return false;
        }
        try {
            return Integer.parseInt(String.valueOf(v)) == 1;
        } catch (NumberFormatException e) {
            return "ok".equalsIgnoreCase(String.valueOf(v));
        }
    }

    public static String accountOf(JSONObject o) {
        if (o == null) {
            return "";
        }
        String s = o.optString("uid", "");
        if (s.isEmpty()) {
            s = o.optString("AC", "");
        }
        return s;
    }

    public static String statusText(JSONObject o) {
        if (!isOnline(o)) {
            return "未登录";
        }
        StringBuilder sb = new StringBuilder("在线");
        String acc = accountOf(o);
        if (!acc.isEmpty()) {
            sb.append(" · ").append(acc);
        }
        int flow = o.optInt("flow", -1);
        int oltime = o.optInt("oltime", -1);
        if (flow >= 0) {
            sb.append("\n本次流量 ").append(flowText(flow));
        }
        if (oltime >= 0) {
            sb.append(" · 在线 ").append(durationText(oltime));
        }
        return sb.toString();
    }

    private static String flowText(int kb) {
        double mb = kb / 1024.0;
        if (mb >= 1024) {
            return String.format(Locale.US, "%.2f GB", mb / 1024.0);
        }
        return String.format(Locale.US, "%.1f MB", mb);
    }

    private static String durationText(int sec) {
        int d = sec / 86400;
        int h = (sec % 86400) / 3600;
        int m = (sec % 3600) / 60;
        if (d > 0) {
            return d + "天" + h + "小时";
        }
        if (h > 0) {
            return h + "小时" + m + "分";
        }
        return m + "分钟";
    }

    public static Result loginMessage(JSONObject o) {
        Result r = new Result();
        if (isOnline(o)) {
            r.ok = true;
            r.message = "登录成功";
            return r;
        }
        String msga = o == null ? "" : o.optString("msga", "");
        if ("clientip online".equals(msga)) {
            r.message = "本机 IP 已在线（可能正用其它账号），请先注销再登录";
            return r;
        }
        if ("error0".equals(msga)) {
            r.message = "本 IP 不允许 Web 方式登录";
            return r;
        }
        if ("error1".equals(msga)) {
            r.message = "本账号不允许 Web 方式登录";
            return r;
        }
        if ("error2".equals(msga)) {
            r.message = "本账号不允许修改密码";
            return r;
        }
        int code = o == null ? -1 : o.optInt("msg", -1);
        String msg;
        switch (code) {
            case 0:
            case 1:
                msg = "账号或密码不正确";
                break;
            case 2:
                msg = "该账号正在使用中（可能已在别的设备登录）";
                break;
            case 3:
                msg = "认证系统繁忙，请稍后再试";
                break;
            case 7:
                msg = "Radius 认证失败";
                break;
            case 8:
                msg = "Radius 认证超时";
                break;
            case 11:
                msg = "认证出现其他错误，请稍后再试";
                break;
            default:
                msg = "登录失败";
                break;
        }
        if (!msga.isEmpty() && !"null".equals(msga) && !"0".equals(msga)) {
            msg += "（" + msga + "）";
        }
        r.message = msg;
        return r;
    }

    public static final class Result {
        public boolean ok;
        public String message;
    }
}
