package com.newtube.mobile.notify;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.ListenableWorker;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * FHTUBE: a check more often than WorkManager's shortest period, 15 minutes. Each check books the next
 * one, by turns under two names, so no work replaces itself while it runs. The periodic work stays as
 * the safety net that starts the chain again should the system have dropped it. A sleeping phone (Doze)
 * still holds checks back until it wakes up.
 */
public final class MinuteWork {
    public static final int SHORTEST_PERIOD = 15;
    private static final String KEY_TURN = "turn";

    private MinuteWork() {
    }

    /** {@code changed}: the interval is new, so what is booked goes; otherwise it is kept. */
    public static void schedule(Context context, Class<? extends ListenableWorker> worker, String name, int minutes, boolean changed) {
        WorkManager work = WorkManager.getInstance(context);
        work.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE,
                new PeriodicWorkRequest.Builder(worker, Math.max(SHORTEST_PERIOD, minutes), TimeUnit.MINUTES)
                        .setConstraints(constraints()).build());
        if (changed || minutes >= SHORTEST_PERIOD) {
            work.cancelUniqueWork(name(name, 0));
            work.cancelUniqueWork(name(name, 1));
        }
        if (minutes < SHORTEST_PERIOD) {
            book(context, worker, name, 0, minutes, ExistingWorkPolicy.KEEP);
        }
    }

    public static void cancel(Context context, String name) {
        WorkManager work = WorkManager.getInstance(context);
        work.cancelUniqueWork(name);
        work.cancelUniqueWork(name(name, 0));
        work.cancelUniqueWork(name(name, 1));
    }

    /** At the end of every check, also a failed one. */
    public static void next(Context context, ListenableWorker done, String name, int minutes) {
        if (minutes < SHORTEST_PERIOD) {
            int turn = done.getInputData().getInt(KEY_TURN, -1);
            // from the periodic work: only where no chain is going
            book(context, done.getClass(), name, nextTurn(turn), minutes, turn < 0 ? ExistingWorkPolicy.KEEP : ExistingWorkPolicy.REPLACE);
        }
    }

    static int nextTurn(int turn) {
        return turn == 0 ? 1 : 0;
    }

    private static void book(Context context, Class<? extends ListenableWorker> worker, String name, int turn, int minutes, ExistingWorkPolicy policy) {
        WorkManager.getInstance(context).enqueueUniqueWork(name(name, turn), policy, new OneTimeWorkRequest.Builder(worker)
                .setInitialDelay(minutes, TimeUnit.MINUTES)
                .setInputData(new Data.Builder().putInt(KEY_TURN, turn).build())
                .setConstraints(constraints()).build());
    }

    private static String name(String name, int turn) {
        return name + "_turn" + turn;
    }

    private static Constraints constraints() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build();
    }
}
