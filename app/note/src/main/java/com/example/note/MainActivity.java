package com.example.note;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.widget.Button;
import android.widget.CalendarView;
import android.widget.EditText;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;

public class MainActivity extends AppCompatActivity {

    CalendarView calendarView;
    EditText noteEditText;
    Button saveButton;
    Button todayButton;
    Button themeButton;
    String fileName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        calendarView = findViewById(R.id.calendarView);
        noteEditText = findViewById(R.id.noteEditText);
        saveButton = findViewById(R.id.saveButton);
        todayButton = findViewById(R.id.todayButton);
        themeButton = findViewById(R.id.themeButton);

        updateSaveButtonState();

        noteEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateSaveButtonState();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Xử lý nút chuyển đổi giao diện Sáng/Tối
        themeButton.setOnClickListener(view -> {
            int currentNightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            if (currentNightMode == Configuration.UI_MODE_NIGHT_YES) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            }
        });

        // Xử lý nút "Hôm nay"
        todayButton.setOnClickListener(view -> {
            Calendar cal = Calendar.getInstance();
            calendarView.setDate(cal.getTimeInMillis());
            loadNote(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        });

        SharedPreferences pref = getPreferences(MODE_PRIVATE);
        int savedYear = pref.getInt("year", 0);
        if(savedYear != 0){
            int month = pref.getInt("month", 0);
            int day = pref.getInt("dayOfMonth", 0);
            Calendar cal = Calendar.getInstance();
            cal.set(savedYear, month, day);
            calendarView.setDate(cal.getTimeInMillis());
            loadNote(savedYear, month, day);
        } else {
            Calendar today = Calendar.getInstance();
            loadNote(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH));
        }

        calendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
            loadNote(year, month, dayOfMonth);
        });

        // Thay đổi xử lý nút Lưu: Gọi API POST thay vì lưu local
        saveButton.setOnClickListener(view -> {
            String noteContent = noteEditText.getText().toString();
            saveNoteToServer(noteContent);
        });
    }

    private void saveNoteToServer(String content) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://dummyjson.com/todos/add");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);

                // Tạo Body JSON
                JSONObject jsonParam = new JSONObject();
                jsonParam.put("todo", content);
                jsonParam.put("completed", false);
                jsonParam.put("userId", 1);

                // Gửi request
                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = jsonParam.toString().getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }

                // Kiểm tra kết quả
                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_CREATED) {
                    runOnUiThread(() -> {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Thông báo")
                                .setMessage("Đã lưu ghi chú thành công")
                                .setPositiveButton("OK", null)
                                .show();
                    });
                } else {
                    runOnUiThread(() -> Toast.makeText(this, "Lỗi server: " + responseCode, Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "Lỗi kết nối mạng", Toast.LENGTH_SHORT).show());
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void loadNote(int year, int month, int dayOfMonth) {
        fileName = String.format("%02d_%02d_%04d", dayOfMonth, month + 1, year);
        noteEditText.setText("");
        SharedPreferences.Editor editor = getPreferences(MODE_PRIVATE).edit();
        editor.putInt("year", year).putInt("month", month).putInt("dayOfMonth", dayOfMonth).apply();
        try {
            FileInputStream fis = openFileInput(fileName);
            BufferedReader reader = new BufferedReader(new InputStreamReader(fis));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line).append("\n");
            fis.close();
            noteEditText.setText(sb.toString().trim());
        } catch (IOException ignored) {}
        updateSaveButtonState();
    }

    private void updateSaveButtonState() {
        String text = noteEditText.getText().toString().trim();
        saveButton.setEnabled(!text.isEmpty());
        saveButton.setAlpha(saveButton.isEnabled() ? 1.0f : 0.5f);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add("12");
        return super.onCreateOptionsMenu(menu);
    }
}
