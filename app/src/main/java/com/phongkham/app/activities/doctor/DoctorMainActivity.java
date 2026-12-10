package com.phongkham.app.activities.doctor;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.phongkham.app.R;
import com.phongkham.app.activities.AuthActivity;
import com.phongkham.app.models.Doctor;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.utils.DateTimeUtils;
import com.phongkham.app.utils.SessionManager;

import java.util.List;

public class DoctorMainActivity extends AppCompatActivity {
    private SessionManager sessionManager;

    private TextView tvDoctorHeaderName;
    private ImageView ivDoctorLogout;
    private TextView tvEditDoctorProfile;
    private TextView tvDoctorFullNameTitle, tvDoctorSpecialty, tvDoctorRoom, tvDoctorFee, tvDoctorExperience, tvDoctorPhone;
    private CardView cardDoctorAppointments, cardDoctorFlexibleSlots, cardDoctorWeeklySchedule;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_doctor_main);

        sessionManager = new SessionManager(this);

        initViews();
        loadDoctorProfile();
        setupListeners();
    }

    private void initViews() {
        tvDoctorHeaderName = findViewById(R.id.tvDoctorHeaderName);
        ivDoctorLogout = findViewById(R.id.ivDoctorLogout);
        tvEditDoctorProfile = findViewById(R.id.tvEditDoctorProfile);

        tvDoctorFullNameTitle = findViewById(R.id.tvDoctorFullNameTitle);
        tvDoctorSpecialty = findViewById(R.id.tvDoctorSpecialty);
        tvDoctorRoom = findViewById(R.id.tvDoctorRoom);
        tvDoctorFee = findViewById(R.id.tvDoctorFee);
        tvDoctorExperience = findViewById(R.id.tvDoctorExperience);
        tvDoctorPhone = findViewById(R.id.tvDoctorPhone);

        cardDoctorAppointments = findViewById(R.id.cardDoctorAppointments);
        cardDoctorFlexibleSlots = findViewById(R.id.cardDoctorFlexibleSlots);
        cardDoctorWeeklySchedule = findViewById(R.id.cardDoctorWeeklySchedule);
    }

    private void loadDoctorProfile() {
        tvDoctorHeaderName.setText(sessionManager.getFullName());
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<Doctor>() {
            @Override public void onLoaded(List<Doctor> entries) {
                if (isFinishing()) return;
                for (Doctor doctor : entries) {
                    if (doctor.getUserId() != sessionManager.getUserId()) continue;
                    tvDoctorHeaderName.setText("Xin chÃ o, " + doctor.getFullName());
                    tvDoctorFullNameTitle.setText(doctor.getDegree() + " " + doctor.getFullName());
                    tvDoctorSpecialty.setText("â€¢ ChuyÃªn khoa: " + doctor.getSpecialtyName());
                    tvDoctorRoom.setText("â€¢ PhÃ²ng khÃ¡m theo ca Ä‘Æ°á»£c phÃ¢n cÃ´ng");
                    tvDoctorFee.setText("â€¢ GiÃ¡ khÃ¡m: " + DateTimeUtils.formatCurrency(doctor.getConsultationFee()));
                    tvDoctorExperience.setText("â€¢ Kinh nghiá»‡m: " + doctor.getExperienceYears() + " nÄƒm");
                    tvDoctorPhone.setText("â€¢ SÄT: " + sessionManager.getPhone());
                    return;
                }
            }

            @Override public void onError(String message) {
                Toast.makeText(DoctorMainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setupListeners() {
        // Card 1: Danh sÃ¡ch ca khÃ¡m
        cardDoctorAppointments.setOnClickListener(v -> {
            Intent intent = new Intent(DoctorMainActivity.this, DoctorAppointmentsActivity.class);
            startActivity(intent);
        });

        cardDoctorFlexibleSlots.setOnClickListener(v -> startActivity(new Intent(this, com.phongkham.app.activities.ClinicScheduleActivity.class)));
        cardDoctorWeeklySchedule.setOnClickListener(v -> startActivity(new Intent(this, com.phongkham.app.activities.ClinicScheduleActivity.class)));
        tvEditDoctorProfile.setVisibility(View.GONE);

        // ÄÄƒng xuáº¥t
        ivDoctorLogout.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("ÄÄƒng xuáº¥t")
                    .setMessage("Báº¡n cÃ³ cháº¯c cháº¯n muá»‘n Ä‘Äƒng xuáº¥t tÃ i khoáº£n BÃ¡c sÄ©?")
                    .setPositiveButton("ÄÄƒng xuáº¥t", (dialog, which) -> {
                        sessionManager.logout();
                        startActivity(new Intent(DoctorMainActivity.this, AuthActivity.class));
                        finish();
                    })
                    .setNegativeButton("Há»§y", null)
                    .show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDoctorProfile();
    }
}
