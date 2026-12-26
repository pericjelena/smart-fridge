package rs.co.smartfridge.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

import rs.co.smartfridge.worker.ExpiryCheckWorker;
import androidx.appcompat.app.AppCompatDelegate;

public class SettingsHelper {

    private static final String PREFS_NAME = "smart_fridge_prefs";
    private static final String KEY_NOTIFICATIONS_ENABLED = "notifications_enabled";
    private static final String KEY_WARNING_DAYS = "warning_days";
    private static final String KEY_NOTIFY_HOUR = "notify_hour";
    private static final String KEY_NOTIFY_MINUTE = "notify_minute";
    private static final String WORK_NAME = "daily_expiry_check";
    private static final String KEY_PIXEL_FONT_ENABLED = "pixel_font_enabled";
    private static final String KEY_DARK_MODE_ENABLED = "dark_mode_enabled";

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isNotificationsEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_NOTIFICATIONS_ENABLED, true);
    }

    public static void setNotificationsEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply();
        applyWorkSchedule(context, true);
    }

    public static int getWarningDays(Context context) {
        return getPrefs(context).getInt(KEY_WARNING_DAYS, 3);
    }

    public static void setWarningDays(Context context, int days) {
        int safeDays = Math.max(1, Math.min(14, days));
        getPrefs(context).edit().putInt(KEY_WARNING_DAYS, safeDays).apply();
    }

    public static int getNotifyHour(Context context) {
        return getPrefs(context).getInt(KEY_NOTIFY_HOUR, 9);
    }

    public static int getNotifyMinute(Context context) {
        return getPrefs(context).getInt(KEY_NOTIFY_MINUTE, 0);
    }

    public static void setNotifyTime(Context context, int hour, int minute) {
        getPrefs(context).edit()
                .putInt(KEY_NOTIFY_HOUR, hour)
                .putInt(KEY_NOTIFY_MINUTE, minute)
                .apply();
        applyWorkSchedule(context, true);
    }

    public static void applyWorkSchedule(Context context, boolean replaceExisting) {
        WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());

        if (!isNotificationsEnabled(context)) {
            workManager.cancelUniqueWork(WORK_NAME);
            return;
        }

        long initialDelayMs = calculateInitialDelayMillis(getNotifyHour(context), getNotifyMinute(context));

        PeriodicWorkRequest dailyWork = new PeriodicWorkRequest.Builder(
                ExpiryCheckWorker.class, 24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .build();

        ExistingPeriodicWorkPolicy policy = replaceExisting
                ? ExistingPeriodicWorkPolicy.REPLACE
                : ExistingPeriodicWorkPolicy.KEEP;

        workManager.enqueueUniquePeriodicWork(WORK_NAME, policy, dailyWork);
    }

    private static long calculateInitialDelayMillis(int targetHour, int targetMinute) {
        Calendar now = Calendar.getInstance();
        Calendar nextRun = Calendar.getInstance();
        nextRun.set(Calendar.HOUR_OF_DAY, targetHour);
        nextRun.set(Calendar.MINUTE, targetMinute);
        nextRun.set(Calendar.SECOND, 0);
        nextRun.set(Calendar.MILLISECOND, 0);

        if (nextRun.before(now)) {
            nextRun.add(Calendar.DAY_OF_MONTH, 1);
        }
        return nextRun.getTimeInMillis() - now.getTimeInMillis();
    }
    public static boolean isPixelFontEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_PIXEL_FONT_ENABLED, true);
    }

    public static void setPixelFontEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_PIXEL_FONT_ENABLED, enabled).apply();
    }
    public static boolean isDarkModeEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_DARK_MODE_ENABLED, false);
    }

    public static void setDarkModeEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_DARK_MODE_ENABLED, enabled).apply();
        applyThemeMode(context);
    }

    public static void applyThemeMode(Context context) {
        AppCompatDelegate.setDefaultNightMode(
                isDarkModeEnabled(context)
                        ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_NO
        );
    }
}