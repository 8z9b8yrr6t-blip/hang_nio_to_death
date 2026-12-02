package com.shuto.happyvalley.niopowerswapassist;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Native Android screen tree corresponding to ContentView's three tabs. */
public final class MainActivity extends Activity {
    private static final int BLUE = Color.rgb(44, 111, 235);
    private static final int INK = Color.rgb(30, 39, 54);
    private static final int MUTED = Color.rgb(111, 122, 138);
    private static final int PAGE = Color.rgb(246, 248, 251);
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private BackendClient backend;
    private LinearLayout root, content, tabs;
    private int currentTab;
    private JSONObject status, widget, profile, nearest;
    private String challengeId;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        backend = new BackendClient(this);
        showTab(0);
        if (backend.apiKey().isEmpty()) settings(); else refreshVehicle();
    }

    @Override public void onDestroy() { io.shutdownNow(); super.onDestroy(); }

    private interface Request { JSONObject run() throws Exception; }
    private interface Success { void accept(JSONObject value) throws Exception; }
    private void run(Request request, Success success) {
        io.execute(() -> {
            try {
                JSONObject value = request.run();
                runOnUiThread(() -> { try { success.accept(value); } catch (Exception e) { error(e); } });
            } catch (Exception e) { runOnUiThread(() -> error(e)); }
        });
    }
    private void error(Exception e) { new AlertDialog.Builder(this).setTitle("请求失败").setMessage(e.getMessage()).setPositiveButton("知道了", null).show(); }

    private int dp(int value) { return Math.round(getResources().getDisplayMetrics().density * value); }
    private LinearLayout vertical() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout horizontal() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }
    private void space(LinearLayout box, int size) { View v = new View(this); box.addView(v, new LinearLayout.LayoutParams(1, dp(size))); }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout box = vertical(); box.setPadding(dp(17), dp(16), dp(17), dp(16));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.WHITE); bg.setCornerRadius(dp(18)); box.setBackground(bg);
        box.setElevation(dp(2));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.bottomMargin = dp(14);
        parent.addView(box, p); return box;
    }
    private void line(LinearLayout parent, String key, String value) {
        LinearLayout row = horizontal(); row.setPadding(0, dp(6), 0, dp(6));
        row.addView(text(key, 14, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(text(value, 14, INK, true)); parent.addView(row);
    }
    private Button button(LinearLayout parent, String label, Runnable click) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextColor(BLUE);
        parent.addView(b, new LinearLayout.LayoutParams(-1, dp(48))); b.setOnClickListener(v -> click.run()); return b;
    }
    private void title(String value) {
        TextView t = text(value, 27, INK, true); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(16); content.addView(t, p);
    }
    private void showTab(int tab) {
        currentTab = tab;
        root = vertical(); root.setBackgroundColor(PAGE); setContentView(root);
        ScrollView scroll = new ScrollView(this); content = vertical(); content.setPadding(dp(18), dp(20), dp(18), dp(20));
        scroll.addView(content); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        tabs = horizontal(); tabs.setBackgroundColor(Color.WHITE); root.addView(tabs, new LinearLayout.LayoutParams(-1, dp(64)));
        String[] names = {"车辆", "换电站", "数据"};
        for (int i = 0; i < names.length; i++) {
            final int next = i; TextView item = text(names[i], 15, i == tab ? BLUE : MUTED, i == tab);
            item.setGravity(Gravity.CENTER); tabs.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
            item.setOnClickListener(v -> { showTab(next); if (next == 1) loadStation(); if (next == 2) loadData(); });
        }
        if (tab == 0) vehicle();
        if (tab == 1) { title("换电站"); button(content, "刷新站点", this::loadStation); }
        if (tab == 2) { title("数据"); button(content, "刷新数据", this::loadData); }
    }

    private static JSONObject obj(JSONObject parent, String key) { return parent == null ? new JSONObject() : parent.optJSONObject(key) == null ? new JSONObject() : parent.optJSONObject(key); }
    private static JSONObject first(JSONObject a, JSONObject b) { return a.length() > 0 ? a : b; }
    private static String val(JSONObject o, String key, String suffix) { return o.has(key) && !o.isNull(key) ? o.optString(key) + suffix : "—"; }
    private void refreshVehicle() {
        run(() -> backend.get("api/v1/vehicle/status"), result -> {
            status = result; if (currentTab == 0) vehicle();
            run(() -> backend.get("api/v1/vehicle/widget-info"), value -> { widget = value; if (currentTab == 0) vehicle(); });
            run(() -> backend.get("api/v1/vehicle/profile"), value -> { profile = value; if (currentTab == 0) vehicle(); });
        });
    }
    private void vehicle() {
        content.removeAllViews(); title("车辆");
        button(content, "设置  ·  刷新", () -> new AlertDialog.Builder(this).setItems(new String[]{"后端设置", "刷新车辆", "蔚来账号登录"},
                (d, which) -> { if (which == 0) settings(); else if (which == 1) refreshVehicle(); else login(); }).show());
        if (status == null) {
            LinearLayout c = card(content); c.addView(text("连接车辆后端", 20, INK, true));
            c.addView(text("NIO 凭证保留在后端，App 只读取车辆状态和位置历史。", 14, MUTED, false));
            button(c, "配置后端", this::settings); return;
        }
        JSONObject data = obj(status, "data"), ws = obj(obj(widget, "data"), "status");
        JSONObject soc = first(obj(data, "soc_status"), obj(ws, "soc_status"));
        JSONObject exterior = first(obj(data, "exterior_status"), obj(ws, "exterior_status"));
        JSONObject connection = first(obj(data, "connection_status"), obj(ws, "connection_status"));
        LinearLayout hero = card(content);
        String name = profile == null ? "我的蔚来" : profile.optString("display_name", "我的蔚来");
        hero.addView(text(name, 23, INK, true)); space(hero, 8);
        hero.addView(text(connection.optBoolean("connected") ? "● 车辆在线" : "● 车辆离线", 14, connection.optBoolean("connected") ? BLUE : MUTED, true));
        space(hero, 12); hero.addView(text(val(soc, "soc", "%"), 45, BLUE, true));
        line(hero, "剩余续航", val(soc, "remaining_range", " km"));
        line(hero, "实际续航", val(soc, "remaining_actual_range", " km"));
        line(hero, "总里程", val(exterior, "mileage", " km"));
        JSONObject hvac = obj(data, "hvac_status");
        LinearLayout metrics = card(content); metrics.addView(text("车辆状态", 18, INK, true));
        line(metrics, "车内温度", val(hvac, "temperature", " °C"));
        line(metrics, "车外温度", val(hvac, "outside_temperature", " °C"));
        line(metrics, "充电功率", val(soc, "charging_power", " kW"));
        JSONObject location = obj(data, "position_status");
        if (location.has("latitude") && location.has("longitude")) {
            LinearLayout map = card(content); map.addView(text("车辆位置", 18, INK, true));
            line(map, "坐标", location.optString("latitude") + ", " + location.optString("longitude"));
            button(map, "地图打开", () -> {
                Uri uri = Uri.parse("geo:" + location.optString("latitude") + "," + location.optString("longitude") + "?q=" + location.optString("latitude") + "," + location.optString("longitude"));
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            });
        }
        LinearLayout actions = card(content); actions.addView(text("快捷车控", 18, INK, true));
        button(actions, "锁车 / 解锁", () -> controlMenu(new String[]{"锁定车辆", "仅解锁车门", "解锁并启动"}, new String[]{"lock", "unlock-doors", "unlock-start"}));
        button(actions, "空调", () -> controlMenu(new String[]{"开启空调", "关闭空调"}, new String[]{"ac-on", "ac-off"}));
        button(actions, "守卫模式 / 寻车", () -> controlMenu(new String[]{"开启守卫模式", "关闭守卫模式", "开始寻车", "停止寻车"}, new String[]{"guard-on", "guard-off", "find", "find-stop"}));
        LinearLayout history = card(content); history.addView(text("记录", 18, INK, true));
        button(history, "行程数据", () -> listPage("行程数据", "api/v1/vehicle/trips?count=20", "distance_kilometers", " km"));
        button(history, "充电记录", () -> listPage("充电记录", "api/v1/vehicle/charging/sessions?limit=50", "energy_kwh", " kWh"));
        button(history, "换电记录", () -> listPage("换电记录", "api/v1/swaps?limit=100", "station_name", ""));
    }

    private void controlMenu(String[] titles, String[] actions) {
        new AlertDialog.Builder(this).setTitle("车辆控制").setItems(titles, (d, index) -> {
            String action = actions[index]; String[] confirms = {"UNLOCK DOORS", "UNLOCK AND START", "LOCK VEHICLE", "ENABLE GUARD MODE", "DISABLE GUARD MODE", "FIND VEHICLE", "STOP FINDING", "START AC", "STOP AC"};
            String[] ids = {"unlock-doors", "unlock-start", "lock", "guard-on", "guard-off", "find", "find-stop", "ac-on", "ac-off"};
            String confirmation = "";
            for (int i = 0; i < ids.length; i++) if (ids[i].equals(action)) confirmation = confirms[i];
            final String confirm = confirmation;
            new AlertDialog.Builder(this).setTitle(titles[index]).setMessage("即将向车辆发送真实控制命令。此操作只发送一次。")
                    .setNegativeButton("取消", null).setPositiveButton("确认执行", (dialog, which) -> {
                        JSONObject payload = new JSONObject();
                        try { payload.put("action", action); payload.put("confirmation", confirm); payload.put("expand_mirrors", false); } catch (Exception ignored) {}
                        run(() -> backend.post("api/v1/vehicle/action", payload, true), result -> {
                            new AlertDialog.Builder(this).setMessage(result.optString("status", "命令已发送")).setPositiveButton("确定", null).show(); refreshVehicle();
                        });
                    }).show();
        }).show();
    }

    private void loadStation() {
        if (currentTab != 1) return;
        run(() -> backend.get("api/v1/stations/nearest"), result -> { nearest = result; showStation(result); });
    }
    private void showStation(JSONObject station) {
        if (currentTab != 1) return;
        content.removeAllViews(); title("换电站");
        button(content, "选择站点", this::stationPicker);
        String id = station.optString("station_id", "");
        if (id.isEmpty()) id = backend.selectedStation();
        LinearLayout info = card(content);
        info.addView(text(station.optString("station_name", "附近换电站"), 21, INK, true));
        line(info, "距离", val(station, "straight_line_distance_km", " km"));
        line(info, "站点 ID", id.isEmpty() ? "—" : id);
        JSONArray readiness = station.optJSONArray("battery_readiness");
        if (readiness != null) for (int i = 0; i < readiness.length(); i++) {
            JSONObject item = readiness.optJSONObject(i);
            if (item != null) line(info,
                    item.optString("capacity_kwh", "?") + " kWh · " + item.optString("slot_id", "?") + " 号位",
                    item.optString("progress_percent", "—") + "% · " + item.optString("charging_remaining_minutes", "—") + " 分钟");
        }
        JSONArray fees = station.optJSONArray("current_fees");
        if (fees != null && fees.length() > 0) {
            LinearLayout fee = card(content); fee.addView(text("当前费用", 18, INK, true));
            for (int i = 0; i < fees.length(); i++) {
                JSONObject entry = fees.optJSONObject(i);
                if (entry != null) line(fee, entry.optString("name", "费用"), entry.optString("fee", "—") + " " + entry.optString("unit", ""));
            }
        }
        final String orderStation = id;
        if (!id.isEmpty()) button(content, "创建真实换电订单", () -> new AlertDialog.Builder(this)
                .setTitle("创建真实换电订单").setMessage("将为当前站点创建真实换电订单。请求只发送一次，不会自动重试。")
                .setNegativeButton("取消", null).setPositiveButton("确认下单", (d, w) -> {
                    JSONObject body = new JSONObject();
                    try { body.put("station_id", orderStation); body.put("confirmation", "CREATE SWAP ORDER"); } catch (Exception ignored) {}
                    run(() -> backend.post("api/v1/swap-orders", body, true), result -> new AlertDialog.Builder(this)
                            .setMessage("订单已创建：" + result.optString("order_id")).setPositiveButton("确定", null).show());
                }).show());
        button(content, "刷新", this::loadStation);
    }
    private void stationPicker() {
        run(() -> backend.get("api/v1/stations?limit=100&offset=0"), result -> {
            JSONArray items = result.optJSONArray("items");
            if (items == null) items = new JSONArray();
            String[] labels = new String[items.length()];
            for (int i = 0; i < items.length(); i++) labels[i] = items.optJSONObject(i).optString("station_name", "换电站");
            final JSONArray stations = items;
            new AlertDialog.Builder(this).setTitle("选择换电站").setItems(labels, (d, index) -> {
                String id = stations.optJSONObject(index).optString("station_id"); backend.selectStation(id);
                run(() -> backend.get("api/v1/stations/" + id + "/live"), this::showStation);
            }).setNegativeButton("取消", null).show();
        });
    }

    private void loadData() {
        if (currentTab != 2) return;
        Calendar start = Calendar.getInstance(); start.add(Calendar.DAY_OF_YEAR, -30);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        fmt.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        String from = Uri.encode(fmt.format(start.getTime())); String to = Uri.encode(fmt.format(new Date()));
        run(() -> backend.get("api/v1/energy/stats?from=" + from + "&to=" + to), this::showData);
    }
    private void showData(JSONObject stats) {
        if (currentTab != 2) return;
        content.removeAllViews(); title("数据");
        LinearLayout overview = card(content); overview.addView(text("最近 30 天 · 用车概览", 18, INK, true));
        line(overview, "区间换电", val(stats, "swap_count", " 次"));
        line(overview, "本月换电", val(stats, "current_month_swap_count", " 次"));
        line(overview, "实际支付（已知）", val(stats, "actual_paid_cny_known", " 元"));
        line(overview, "优惠券减免（已知）", val(stats, "coupon_discount_cny_known", " 元"));
        LinearLayout energy = card(content); energy.addView(text("能量统计", 18, INK, true));
        energy.addView(text(stats.optBoolean("energy_coverage_complete") ? "能量覆盖完整" : "能量覆盖不完整；数值只代表有依据的已知部分", 13, MUTED, false));
        line(energy, "换电电量", val(stats, "swap_energy_kwh_known", " kWh"));
        line(energy, "充电电量", val(stats, "charging_energy_kwh_estimated", " kWh"));
        line(energy, "已知能量合计", val(stats, "total_energy_kwh_known", " kWh"));
        LinearLayout other = card(content); other.addView(text("更多", 18, INK, true));
        button(other, "可用优惠券", this::coupons);
        button(other, "今日签到", () -> new AlertDialog.Builder(this).setTitle("今日签到")
                .setMessage("轻点一次发送今日签到，不自动重试。")
                .setNegativeButton("取消", null).setPositiveButton("签到", (d, w) -> run(
                        () -> backend.post("api/v1/check-in", null, false), value -> new AlertDialog.Builder(this)
                                .setMessage(value.toString()).setPositiveButton("确定", null).show())).show());
        button(content, "刷新", this::loadData);
    }

    private void listPage(String heading, String path, String field, String suffix) {
        run(() -> backend.get(path), result -> {
            content.removeAllViews(); title(heading); button(content, "返回", () -> { showTab(currentTab); if (currentTab == 2) loadData(); });
            JSONArray items = result.optJSONArray("items");
            if (items == null || items.length() == 0) { card(content).addView(text("暂无记录", 16, MUTED, false)); return; }
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i); if (item == null) continue;
                LinearLayout row = card(content);
                row.addView(text(val(item, field, suffix), 17, INK, true));
                for (String key : new String[]{"started_at", "station_name", "order_no", "created_at", "duration_minutes"}) {
                    if (item.has(key)) line(row, key.replace('_', ' '), item.optString(key));
                }
                row.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(heading).setMessage(item.toString()).setPositiveButton("关闭", null).show());
            }
        });
    }

    private void coupons() {
        run(() -> backend.get("api/v1/coupons/available?limit=20&offset=0"), result -> {
            content.removeAllViews(); title("可用优惠券");
            button(content, "返回数据", () -> { showTab(2); loadData(); });
            JSONArray items = result.optJSONArray("coupons");
            if (items == null || items.length() == 0) { card(content).addView(text("暂无可用优惠券", 16, MUTED, false)); return; }
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i); if (item == null) continue;
                LinearLayout row = card(content);
                String name = item.optString("coupon_name", item.optString("couponName", item.optString("name", "可用卡券")));
                row.addView(text(name, 17, INK, true));
                row.addView(text(item.optString("sub_title", item.optString("description", "")), 13, MUTED, false));
            }
        });
    }

    private EditText input(LinearLayout box, String hint, String value) {
        EditText e = new EditText(this); e.setSingleLine(true); e.setHint(hint); e.setText(value);
        box.addView(e, new LinearLayout.LayoutParams(-1, dp(54))); return e;
    }
    private void settings() {
        LinearLayout box = vertical(); box.setPadding(dp(22), dp(10), dp(22), dp(4));
        EditText url = input(box, "后端地址", backend.baseUrl());
        EditText key = input(box, "API Key", backend.apiKey());
        EditText control = input(box, "车控 Key（可选）", backend.controlKey());
        new AlertDialog.Builder(this).setTitle("后端设置").setView(box).setNegativeButton("取消", null)
                .setPositiveButton("保存", (d, w) -> {
                    try { backend.save(url.getText().toString(), key.getText().toString(), control.getText().toString()); refreshVehicle(); }
                    catch (Exception e) { error(e); }
                }).show();
    }
    private void login() {
        LinearLayout box = vertical(); box.setPadding(dp(22), 0, dp(22), 0);
        EditText mobile = input(box, "中国大陆手机号", "");
        new AlertDialog.Builder(this).setTitle("短信验证码登录").setView(box).setNegativeButton("取消", null)
                .setPositiveButton("获取验证码", (d, w) -> {
                    String phone = mobile.getText().toString().trim();
                    if (!phone.matches("1[3-9][0-9]{9}")) { error(new IllegalArgumentException("请输入有效的 11 位手机号")); return; }
                    JSONObject payload = new JSONObject(); try { payload.put("mobile", phone); } catch (Exception ignored) {}
                    run(() -> backend.post("api/v1/auth/sms", payload, false), value -> {
                        challengeId = value.optString("challenge_id"); loginCode();
                    });
                }).show();
    }
    private void loginCode() {
        EditText code = new EditText(this); code.setHint("6 位验证码"); code.setSingleLine(true); code.setInputType(2);
        new AlertDialog.Builder(this).setTitle("输入验证码").setView(code).setNegativeButton("取消", null)
                .setPositiveButton("登录", (d, w) -> {
                    String value = code.getText().toString();
                    if (!value.matches("[0-9]{6}")) { error(new IllegalArgumentException("请输入 6 位数字验证码")); return; }
                    JSONObject payload = new JSONObject();
                    try { payload.put("challenge_id", challengeId); payload.put("verification_code", value); } catch (Exception ignored) {}
                    run(() -> backend.post("api/v1/auth/login", payload, false), result -> {
                        new AlertDialog.Builder(this).setMessage("登录成功").setPositiveButton("确定", null).show(); refreshVehicle();
                    });
                }).show();
    }
}
