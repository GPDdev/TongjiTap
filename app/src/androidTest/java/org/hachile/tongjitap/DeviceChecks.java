package org.hachile.tongjitap;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Exercises production filtering and persistence without changing any user settings. */
public final class DeviceChecks extends Instrumentation {
    private static final String FIXTURE = "org.hachile.tongjitap.fixture";
    private String suite;
    private String upgradeFrom;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        suite = args == null ? "regression" : args.getString("suite", "regression");
        upgradeFrom = args == null ? null : args.getString("upgradeFrom");
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            check("org.hachile.tongjitap".equals(getTargetContext().getPackageName()), "Wrong package");
            switch (suite) {
                case "integration" -> targets();
                case "onboarding" -> preferences();
                case "formal" -> releases();
                case "regression" -> {
                    targets();
                    preferences();
                    releases();
                }
                default -> throw new IllegalArgumentException("Unknown suite " + suite);
            }
            if (upgradeFrom != null) liveUpdate();
            result.putString("stream", "\nPASS: " + suite + " " + BuildConfig.VERSION_NAME + "\n");
            finish(Activity.RESULT_OK, result);
        } catch (Exception | AssertionError error) {
            result.putString("stream", "\nFAIL: " + error + "\n");
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void targets() {
        Context context = getTargetContext();
        check(TapTarget.allowed(FIXTURE, 0), "Local test app should be eligible");
        for (String name : new String[]{null, "", BuildConfig.APPLICATION_ID, "com.tencent.mm",
                "com.tencent.mm.worker", "com.tencent.wework"}) {
            check(!TapTarget.allowed(name, 0), "Invalid target accepted: " + name);
        }
        check(!TapTarget.allowed("sample.system", ApplicationInfo.FLAG_SYSTEM), "System app accepted");
        check(!TapTarget.allowed("sample.updated", ApplicationInfo.FLAG_UPDATED_SYSTEM_APP), "System update accepted");
        check(TapTarget.resolve(context, FIXTURE) != null, "Install the counter fixture");
        check(TapTarget.resolve(context, "com.android.settings") == null, "Settings must stay excluded");
        check(TapTarget.installed(context).stream().filter(app -> app.name.equals(FIXTURE)).count() == 1,
                "Counter missing or duplicated in app picker");
    }

    private void preferences() throws Exception {
        SharedPreferences scratch = getTargetContext().getSharedPreferences("device_checks", Context.MODE_PRIVATE);
        Context isolated = new ContextWrapper(getTargetContext()) {
            @Override public SharedPreferences getSharedPreferences(String name, int mode) { return scratch; }
        };
        scratch.edit().clear().apply();
        try {
            Store store = new Store(isolated);
            AppPreferences app = new AppPreferences(isolated);
            check(!store.accepted() && !app.tutorialDone() && !app.updateReminder(), "Unexpected first-run state");
            store.accept();
            app.finishTutorial();
            app.updateReminder(true);
            check(new Store(isolated).accepted() && new AppPreferences(isolated).tutorialDone()
                    && new AppPreferences(isolated).updateReminder(), "First-run choices were lost");
            JSONObject legacy = new JSONObject().put("version", 1).put("loops", 3)
                    .put("width", 400).put("height", 800).put("rotation", 0)
                    .put("steps", new JSONArray().put(new JSONObject().put("x", 200).put("y", 400)
                            .put("duration", 75).put("wait", 300)));
            scratch.edit().putString("draft", legacy.toString()).apply();
            ScreenInfo screen = new ScreenInfo(400, 800, 0);
            Store.Draft draft = store.load(screen);
            check(draft.loops == 3 && draft.steps.size() == 1 && store.target().isEmpty(),
                    "Legacy draft must require a new explicit target choice");
            store.save(draft);
            check(store.load(screen).steps.get(0).durationMs == 75, "Timing lost on migration");
            SpeedConfig speed = new SpeedConfig();
            check(speed.drag(1, 50, 100) == 1.25f, "Unexpected gesture speed");
            check(Tabs.ORDER.equals(Arrays.asList(Tabs.LOOP, Tabs.RELAY, Tabs.STRIDE, Tabs.MORE)), "Tab order");
            check(Tabs.restore(1) == Tabs.STRIDE && Tabs.restore(4) == Tabs.LOOP, "Saved tab compatibility");
        } finally {
            scratch.edit().clear().apply();
        }
    }

    private void releases() throws Exception {
        String current = "v" + BuildConfig.VERSION_NAME;
        String next = "v999.0.0";
        check(current.equals(UpdateChecker.published(release(current).toString())), "Current release missing");
        check(UpdateChecker.available(release(current).toString()) == null, "Duplicate update");
        check(next.equals(UpdateChecker.available(release(next).toString())), "New version missed");
        check(UpdateChecker.available(release("v0.0.1").toString()) == null, "Downgrade offered");
        for (String flag : new String[]{"draft", "prerelease"}) {
            check(UpdateChecker.published(release(next).put(flag, true).toString()) == null, "Accepted " + flag);
        }
        check(UpdateChecker.published(release("ui-" + next).toString()) == null, "Wrong channel");
        for (String key : new String[]{"name", "state", "size", "browser_download_url"}) {
            JSONObject invalid = release(next);
            invalid.getJSONArray("assets").getJSONObject(0).put(key, key.equals("size") ? 0 : "unexpected");
            check(UpdateChecker.published(invalid.toString()) == null, "Accepted bad asset " + key);
        }
        check(UpdateChecker.DOWNLOAD.equals("https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"),
                "Wrong stable download URL");
    }

    private static JSONObject release(String tag) throws Exception {
        JSONObject asset = new JSONObject().put("name", "tongjitap.apk").put("state", "uploaded").put("size", 100)
                .put("browser_download_url", "https://github.com/GPDdev/TongjiTap/releases/download/" + tag + "/tongjitap.apk");
        return new JSONObject().put("tag_name", tag).put("draft", false).put("prerelease", false)
                .put("assets", new JSONArray().put(asset));
    }

    private void liveUpdate() throws Exception {
        UpdateChecker checker = new UpdateChecker();
        try {
            CompletableFuture<String> response = new CompletableFuture<>();
            checker.manual(response::complete);
            String tag = response.get(20, TimeUnit.SECONDS);
            check(("v" + BuildConfig.VERSION_NAME).equals(tag), "Unexpected Latest release " + tag);
            check(ReleaseVersion.newer(tag, upgradeFrom), "Upgrade not detected from " + upgradeFrom);
            check(!ReleaseVersion.newer(tag, BuildConfig.VERSION_NAME), "Same-version reminder");
        } finally {
            checker.close();
        }
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
