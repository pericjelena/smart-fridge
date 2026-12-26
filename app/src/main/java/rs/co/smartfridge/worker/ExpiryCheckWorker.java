package rs.co.smartfridge.worker;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.ArrayList;
import java.util.List;

import rs.co.smartfridge.MainActivity;
import rs.co.smartfridge.R;
import rs.co.smartfridge.service.FridgeService;
import rs.co.smartfridge.data.entity.FridgeItemDisplay;
import rs.co.smartfridge.util.SettingsHelper;

public class ExpiryCheckWorker extends Worker {

    public static final String KEY_MANUAL_TEST = "is_manual_test";
    private static final String CHANNEL_ID = "smart_fridge_expiry_channel";
    private static final int NOTIFICATION_ID = 1001;

    public ExpiryCheckWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        boolean isManualTest = getInputData().getBoolean(KEY_MANUAL_TEST, false);

        if (!isManualTest && !SettingsHelper.isNotificationsEnabled(context)) {
            return Result.success();
        }

        FridgeService fridgeService = new FridgeService(context);
        int warningDays = SettingsHelper.getWarningDays(context);

        long now = System.currentTimeMillis();
        long threshold = now + (warningDays * 24L * 60 * 60 * 1000);

        List<FridgeItemDisplay> urgentItems = fridgeService.getItemsExpiringBeforeSync(threshold);
        if (urgentItems == null || urgentItems.isEmpty()) {
            if (isManualTest) {
                showNotification(context,
                        "Smart Fridge – Sve je sveže",
                        "Nema namirnica kojima rok ističe u narednih " + warningDays + " dana.");
            }
            return Result.success();
        }

        List<String> expiredNames = new ArrayList<>();
        List<String> soonNames = new ArrayList<>();

        for (FridgeItemDisplay item : urgentItems) {
            if (item.expiryDate < now) {
                expiredNames.add(item.productName);
            } else {
                soonNames.add(item.productName);
            }
        }

        StringBuilder body = new StringBuilder();
        if (!expiredNames.isEmpty()) {
            body.append("Istekao rok: ").append(String.join(", ", expiredNames));
        }
        if (!soonNames.isEmpty()) {
            if (body.length() > 0) body.append("\n");
            body.append("Ističe za ≤").append(warningDays).append(" d: ").append(String.join(", ", soonNames));
        }

        showNotification(context, "Smart Fridge – Provera rokova", body.toString());
        return Result.success();
    }

    private void showNotification(Context context, String title, String message) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Rokovi trajanja namirnica",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Obaveštenja za namirnice kojima uskoro ističe ili je istekao rok");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, 0, intent, PendingIntent.FLAG_IMMUTABLE);

        // Ako nisi crtala posebnu ic_notify_large, ovde samo stavi R.drawable.ic_app_fridge
        Bitmap largeIcon = BitmapFactory.decodeResource(
                context.getResources(),
                R.drawable.ic_notify_large
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notify_small)
                .setLargeIcon(largeIcon)
                .setColor(Color.parseColor("#0288D1"))
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
    }
}