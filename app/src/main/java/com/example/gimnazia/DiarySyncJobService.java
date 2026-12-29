package com.example.gimnazia;

import android.app.job.JobParameters;
import android.app.job.JobService;

import java.util.List;

public class DiarySyncJobService extends JobService {

    private volatile boolean running;

    @Override
    public boolean onStartJob(final JobParameters params) {
        if (running) {
            return true;
        }
        running = true;
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    ESchoolsScheduleRepository repository =
                            new ESchoolsScheduleRepository(DiarySyncJobService.this);
                    List<ESchoolsScheduleRepository.Day> days =
                            repository.loadWeekSync(DiaryCache.todayDateKey());
                    if (days != null) {
                        DiarySyncNotifier.process(DiarySyncJobService.this, days);
                    } else if (!new ESchoolsClient(DiarySyncJobService.this).hasSession()) {
                        DiarySyncScheduler.cancel(DiarySyncJobService.this);
                    }
                    repository.shutdown();
                } catch (Throwable ignored) {
                } finally {
                    running = false;
                    jobFinished(params, false);
                }
            }
        }, "diary-sync");
        worker.start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        running = false;
        return true;
    }
}
