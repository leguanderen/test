package com.example.music;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    Button button;
    Button nextButton;
    Button themeButton;
    ImageView imageView;
    Context context;
    SeekBar seekBar;
    TextView timeTextView;
    boolean isPlaying = false;
    
    String currentImageUrl = "https://static-cse.canva.com/blob/1379502/1600w-1Nr6gsUndKw.jpg";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        context = this;
        setContentView(R.layout.activity_main);
        button = findViewById(R.id.button);
        nextButton = findViewById(R.id.nextButton);
        themeButton = findViewById(R.id.themeButton);
        imageView = findViewById(R.id.imageView);
        seekBar = findViewById(R.id.seekBar);
        timeTextView = findViewById(R.id.timeTextView);

        // Khôi phục trạng thái từ SharedPreferences (cho trường hợp kill app)
        SharedPreferences pref = getSharedPreferences("MusicPrefs", MODE_PRIVATE);
        currentImageUrl = pref.getString("current_image_url", currentImageUrl);
        int savedProgress = pref.getInt("progress", 0);

        // Khôi phục URL ảnh nếu có từ savedInstanceState (cho trường hợp xoay màn hình)
        if (savedInstanceState != null) {
            currentImageUrl = savedInstanceState.getString("current_image_url");
        }

        // Tải ảnh bìa
        MyThread myThread = new MyThread(currentImageUrl, context);
        myThread.start();

        // Hiển thị tiến trình đã lưu lên giao diện ngay cả khi chưa nhấn Play
        seekBar.setProgress(savedProgress);
        updateTimeText(savedProgress);

        // Đồng bộ trạng thái giao diện với MediaPlayer đang chạy trong Service
        if (MyService.mediaPlayer != null && MyService.mediaPlayer.isPlaying()) {
            isPlaying = true;
            button.setText("Pause");
            updateSeekBar();
        }

        themeButton.setOnClickListener(view -> {
            int currentNightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            if (currentNightMode == Configuration.UI_MODE_NIGHT_YES) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            }
        });

        button.setOnClickListener(view -> {
            if (isPlaying) {
                if (MyService.mediaPlayer != null && MyService.mediaPlayer.isPlaying()) {
                    MyService.mediaPlayer.pause();
                    isPlaying = false;
                    button.setText("Play");
                    // Lưu lại tiến trình khi nhấn Pause
                    saveProgress();
                }
            } else {
                startService(new Intent(this, MyService.class));
                isPlaying = true;
                button.setText("Pause");
                updateSeekBar();
            }
        });

        nextButton.setOnClickListener(view -> {
            currentImageUrl = "https://abbasite.com/uploads/2018/04/262.jpg";
            new MyThread(currentImageUrl, context).start();

            // Lưu URL ảnh mới vào SharedPreferences
            getSharedPreferences("MusicPrefs", MODE_PRIVATE).edit()
                    .putString("current_image_url", currentImageUrl)
                    .putInt("progress", 0) // Reset tiến trình về 0
                    .apply();

            if (MyService.mediaPlayer != null) {
                MyService.mediaPlayer.seekTo(0);
                if (!MyService.mediaPlayer.isPlaying()) {
                    MyService.mediaPlayer.start();
                    isPlaying = true;
                    button.setText("Pause");
                    updateSeekBar();
                }
            } else {
                startService(new Intent(this, MyService.class));
                isPlaying = true;
                button.setText("Pause");
                updateSeekBar();
            }
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && MyService.mediaPlayer != null) {
                    MyService.mediaPlayer.seekTo(progress);
                    updateTimeText(progress);
                    saveProgress();
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("current_image_url", currentImageUrl);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateSeekBar();
    }

    private void updateSeekBar() {
        Handler handler = new Handler();
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (MyService.mediaPlayer != null) {
                    int currentPosition = MyService.mediaPlayer.getCurrentPosition();
                    if (MyService.mediaPlayer.isPlaying()) {
                        isPlaying = true;
                        seekBar.setMax(MyService.mediaPlayer.getDuration());
                        seekBar.setProgress(currentPosition);
                        updateTimeText(currentPosition);
                        // Lưu tiến trình liên tục khi đang phát
                        saveProgress();
                    }
                }
                handler.postDelayed(this, 1000);
            }
        }, 0);
    }

    private void saveProgress() {
        if (MyService.mediaPlayer != null) {
            getSharedPreferences("MusicPrefs", MODE_PRIVATE).edit()
                    .putInt("progress", MyService.mediaPlayer.getCurrentPosition())
                    .putString("current_image_url", currentImageUrl)
                    .apply();
        }
    }

    private void updateTimeText(int currentMillis) {
        int seconds = (currentMillis / 1000) % 60;
        int minutes = (currentMillis / (1000 * 60)) % 60;
        timeTextView.setText(String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds));
    }

    @Override
    protected void onStop() {
        super.onStop();
        saveProgress();
        if (isPlaying && ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            Intent notificationIntent = new Intent(context, MainActivity.class);
            notificationIntent.setAction(Intent.ACTION_MAIN);
            notificationIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE);
            NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
            NotificationCompat.Builder builder = new NotificationCompat.Builder(this, "default")
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("Music")
                    .setContentText("Nhạc đang phát")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setSound(null)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true);
            notificationManager.notify(1, builder.build());
        }
    }
}
