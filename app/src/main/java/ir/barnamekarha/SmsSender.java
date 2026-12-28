package ir.barnamekarha;

import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.telephony.SmsManager;
import java.util.ArrayList;

public final class SmsSender {
    private SmsSender() {}

    // Sends only the NEW tasks assigned to the selected phone number.
    // Returns 1 when queued, 0 when no eligible tasks exist, -1 on error.
    public static int sendTasksToPhone(Context context, int subscriptionId, String selectedPhone) {
        if (Build.VERSION.SDK_INT >= 23 &&
            context.checkSelfPermission(android.Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return -1;

        String phone = normalizePhone(selectedPhone);
        if (phone.isEmpty()) return -1;

        ArrayList<String> tasks = new ArrayList<>();
        SQLiteDatabase db = null;
        try {
            db = context.openOrCreateDatabase("tasks.db", Context.MODE_PRIVATE, null);
            Cursor c = db.rawQuery(
                "SELECT title,phone FROM tasks WHERE status='جدید' AND phone IS NOT NULL AND TRIM(phone)<>'' ORDER BY id", null);
            while (c.moveToNext()) {
                String taskPhone = normalizePhone(c.getString(1));
                String title = c.getString(0);
                if (phone.equals(taskPhone) && title != null && !title.trim().isEmpty())
                    tasks.add(title.trim());
            }
            c.close();
        } catch (Exception e) {
            return -1;
        } finally {
            if (db != null) db.close();
        }

        if (tasks.isEmpty()) return 0;
        try {
            SmsManager manager;
            if (Build.VERSION.SDK_INT >= 22 && subscriptionId >= 0)
                manager = SmsManager.getSmsManagerForSubscriptionId(subscriptionId);
            else
                manager = SmsManager.getDefault();

            StringBuilder body = new StringBuilder("یادآوری کارهای شما در دورهمی رهیاری سه شنبه:");
            int n = 1;
            for (String task : tasks)
                body.append("\\n").append(n++).append("- ").append(task);

            ArrayList<String> parts = manager.divideMessage(body.toString());
            if (parts.size() == 1)
                manager.sendTextMessage(phone, null, body.toString(), null, null);
            else
                manager.sendMultipartTextMessage(phone, null, parts, null, null);
            return 1;
        } catch (Exception e) {
            return -1;
        }
    }

    private static String normalizePhone(String raw) {
        if (raw == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i=0; i<raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch >= '۰' && ch <= '۹') ch = (char)('0' + ch - '۰');
            else if (ch >= '٠' && ch <= '٩') ch = (char)('0' + ch - '٠');
            if (Character.isDigit(ch) || (ch == '+' && b.length() == 0)) b.append(ch);
        }
        return b.toString();
    }
}
