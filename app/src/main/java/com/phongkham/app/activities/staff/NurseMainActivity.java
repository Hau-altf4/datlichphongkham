package com.phongkham.app.activities.staff;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.activities.AuthActivity;
import com.phongkham.app.adapters.AppointmentAdapter;
import com.phongkham.app.models.Appointment;
import com.phongkham.app.models.User;
import com.phongkham.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class NurseMainActivity extends AppCompatActivity {
    private SessionManager sessionManager;

    private TextView tvNurseHeaderName, tvCurrentCallingNumber, tvCurrentCallingPatient, tvCurrentCallingRoom, tvNurseQueueTitle, tvNurseEmptyState;
    private ImageView ivNurseLogout;
    private Button btnRecallPatient, btnCallNext;
    private EditText etNurseSearch;
    private RecyclerView rvNurseQueue;

    private List<Appointment> allList = new ArrayList<>();
    private List<Appointment> displayList = new ArrayList<>();
    private AppointmentAdapter adapter;
    private Appointment currentCallingAppt = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nurse_main);

        sessionManager = new SessionManager(this);

        initViews();
        setupListeners();
    }

    private void initViews() {
        tvNurseHeaderName = findViewById(R.id.tvNurseHeaderName);
        tvCurrentCallingNumber = findViewById(R.id.tvCurrentCallingNumber);
        tvCurrentCallingPatient = findViewById(R.id.tvCurrentCallingPatient);
        tvCurrentCallingRoom = findViewById(R.id.tvCurrentCallingRoom);
        tvNurseQueueTitle = findViewById(R.id.tvNurseQueueTitle);
        tvNurseEmptyState = findViewById(R.id.tvNurseEmptyState);
        ivNurseLogout = findViewById(R.id.ivNurseLogout);
        btnRecallPatient = findViewById(R.id.btnRecallPatient);
        btnCallNext = findViewById(R.id.btnCallNext);
        etNurseSearch = findViewById(R.id.etNurseSearch);
        rvNurseQueue = findViewById(R.id.rvNurseQueue);

        tvNurseHeaderName.setText("Y TÃ¡: " + sessionManager.getFullName());
        rvNurseQueue.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadQueue() {
        ClinicSocketService.listAppointments("CLINICAL_NURSE_QUEUE", null, new ClinicSocketService.ListCallback() {
            @Override public void onLoaded(List<Appointment> appointments) {
                if (isFinishing()) return;
                allList = appointments;
                filterQueue();
            }
            @Override public void onError(String message) {
                Toast.makeText(NurseMainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void filterQueue() {
        String keyword = etNurseSearch.getText().toString().trim().toLowerCase();
        displayList.clear();

        for (Appointment a : allList) {
            if (keyword.isEmpty() ||
                    a.getPatientName().toLowerCase().contains(keyword) ||
                    a.getPatientPhone().toLowerCase().contains(keyword) ||
                    a.getAppointmentCode().toLowerCase().contains(keyword) ||
                    String.valueOf(a.getQueueNumber()).contains(keyword)) {
                displayList.add(a);
            }
        }

        tvNurseQueueTitle.setText("Danh SÃ¡ch Bá»‡nh NhÃ¢n Äang Chá» Äo Sinh Hiá»‡u & KhÃ¡m (" + displayList.size() + ")");

        if (displayList.isEmpty()) {
            tvNurseEmptyState.setVisibility(View.VISIBLE);
            rvNurseQueue.setVisibility(View.GONE);
        } else {
            tvNurseEmptyState.setVisibility(View.GONE);
            rvNurseQueue.setVisibility(View.VISIBLE);

            adapter = new AppointmentAdapter(this, displayList, User.ROLE_NURSE, new AppointmentAdapter.OnAppointmentActionListener() {
                @Override
                public void onPrimaryAction(Appointment appointment) {
                    // Má»Ÿ mÃ n hÃ¬nh Äo chá»‰ sá»‘ sinh hiá»‡u (Menu 3.8)
                    Intent intent = new Intent(NurseMainActivity.this, NurseMeasureVitalsActivity.class);
                    intent.putExtra("appointment", appointment);
                    startActivity(intent);
                }

                @Override
                public void onSecondaryAction(Appointment appointment) {

                }

                @Override
                public void onItemClick(Appointment appointment) {
                    showCallingDialog(appointment);
                }
            });
            rvNurseQueue.setAdapter(adapter);
        }
    }

    private void showCallingDialog(Appointment appt) {
        currentCallingAppt = appt;
        tvCurrentCallingNumber.setText("#" + appt.getQueueNumber());
        tvCurrentCallingPatient.setText("Bá»‡nh nhÃ¢n: " + appt.getPatientName());
        tvCurrentCallingRoom.setText("PhÃ²ng khÃ¡m: " + appt.getRoomCode() + " - " + appt.getDoctorName());

        new AlertDialog.Builder(this)
                .setTitle("ðŸ“¢ Gá»i Bá»‡nh NhÃ¢n VÃ o PhÃ²ng")
                .setMessage("â€¢ Sá»‘ thá»© tá»±: #" + appt.getQueueNumber() + "\n" +
                        "â€¢ Há» tÃªn: " + appt.getPatientName() + " (" + appt.getPatientPhone() + ")\n" +
                        "â€¢ PhÃ²ng khÃ¡m: " + appt.getRoomCode() + "\n" +
                        "â€¢ BÃ¡c sÄ©: " + appt.getDoctorName() + "\n\n" +
                        "Chá»n hÃ nh Ä‘á»™ng tiáº¿p theo:")
                .setPositiveButton("Äo Chá»‰ Sá»‘ Sinh Hiá»‡u", (dialog, which) -> {
                    Intent intent = new Intent(NurseMainActivity.this, NurseMeasureVitalsActivity.class);
                    intent.putExtra("appointment", appt);
                    startActivity(intent);
                })
                .setNeutralButton("ÄÃ³ng", null)
                .show();
    }

    private void setupListeners() {
        findViewById(R.id.btnNurseSchedule).setOnClickListener(v -> startActivity(new Intent(this,
                com.phongkham.app.activities.ClinicScheduleActivity.class)));
        findViewById(R.id.btnNurseAssets).setOnClickListener(v -> startActivity(
                new Intent(this, com.phongkham.app.activities.ClinicOperationsActivity.class)));
        btnCallNext.setOnClickListener(v -> {
            for (Appointment a : displayList) {
                if (Appointment.STATUS_ARRIVED.equals(a.getStatus())) {
                    showCallingDialog(a);
                    return;
                }
            }
            Toast.makeText(this, "KhÃ´ng cÃ²n bá»‡nh nhÃ¢n nÃ o Ä‘ang chá» tiáº¿p theo!", Toast.LENGTH_SHORT).show();
        });

        btnRecallPatient.setOnClickListener(v -> {
            if (currentCallingAppt != null) {
                currentCallingAppt.setCallCount(currentCallingAppt.getCallCount() + 1);
                Toast.makeText(this, "ðŸ”Š Äang phÃ¡t thÃ´ng bÃ¡o gá»i láº¡i láº§n " + currentCallingAppt.getCallCount() + " cho STT #" + currentCallingAppt.getQueueNumber(), Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "ChÆ°a cÃ³ bá»‡nh nhÃ¢n nÃ o Ä‘Æ°á»£c chá»n Ä‘á»ƒ gá»i láº¡i!", Toast.LENGTH_SHORT).show();
            }
        });

        etNurseSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterQueue();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        ivNurseLogout.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("ÄÄƒng xuáº¥t")
                    .setMessage("Báº¡n cÃ³ cháº¯c cháº¯n muá»‘n Ä‘Äƒng xuáº¥t tÃ i khoáº£n Y tÃ¡?")
                    .setPositiveButton("ÄÄƒng xuáº¥t", (dialog, which) -> {
                        sessionManager.logout();
                        startActivity(new Intent(NurseMainActivity.this, AuthActivity.class));
                        finish();
                    })
                    .setNegativeButton("Há»§y", null)
                    .show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadQueue();
    }
}
