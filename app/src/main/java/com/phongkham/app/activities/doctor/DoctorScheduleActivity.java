package com.phongkham.app.activities.doctor;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.phongkham.app.R;
import com.phongkham.app.models.Doctor;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.utils.SessionManager;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class DoctorScheduleActivity extends AppCompatActivity {
    private ImageView ivBack;
    private EditText etWorkingDays, etDoctorBio, etLeaveDate, etLeaveReason;
    private Button btnSubmitLeave, btnSaveSchedule;

    private SessionManager sessionManager;
    private Doctor doctor;
    private String selectedLeaveDate = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_doctor_schedule);

        sessionManager = new SessionManager(this);
        doctor = (Doctor) getIntent().getSerializableExtra("doctor");

        initViews();
        displayData();
        setupDatePicker();
        setupListeners();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        etWorkingDays = findViewById(R.id.etWorkingDays);
        etDoctorBio = findViewById(R.id.etDoctorBio);
        etLeaveDate = findViewById(R.id.etLeaveDate);
        etLeaveReason = findViewById(R.id.etLeaveReason);
        btnSubmitLeave = findViewById(R.id.btnSubmitLeave);
        btnSaveSchedule = findViewById(R.id.btnSaveSchedule);
    }

    private void displayData() {
        if (doctor != null) {
            etWorkingDays.setText(doctor.getWorkingDays());
            etDoctorBio.setText(doctor.getBio());
            return;
        }
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<Doctor>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                if (isFinishing() || isDestroyed()) return;
                for (Doctor d : rows) {
                    if (d.getUserId() == sessionManager.getUserId()) {
                        doctor = d;
                        etWorkingDays.setText(d.getWorkingDays());
                        etDoctorBio.setText(d.getBio());
                        break;
                    }
                }
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void setupDatePicker() {
        etLeaveDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                Calendar cal = Calendar.getInstance();
                cal.set(year, month, dayOfMonth);
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                selectedLeaveDate = sdf.format(cal.getTime());
                etLeaveDate.setText(selectedLeaveDate);
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
            dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
            dialog.show();
        });
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());

        btnSaveSchedule.setOnClickListener(v -> {
            JSONObject data = new JSONObject();
            try {
                if (doctor != null) data.put("id", doctor.getId());
                data.put("workingDays", etWorkingDays.getText().toString().trim());
                data.put("bio", etDoctorBio.getText().toString().trim());
            } catch (JSONException ignored) {}

            TcpClient.sendRequest("DOCTOR_SAVE", data, new TcpClient.ResponseCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(DoctorScheduleActivity.this, "Đã cập nhật lịch làm việc lên Server TCP!", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(DoctorScheduleActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });

        btnSubmitLeave.setOnClickListener(v -> {
            if (selectedLeaveDate.isEmpty()) {
                Toast.makeText(this, "Vui lòng chọn ngày muốn đăng ký nghỉ!", Toast.LENGTH_SHORT).show();
                return;
            }
            String reason = etLeaveReason.getText().toString().trim();

            new AlertDialog.Builder(this)
                    .setTitle("Xác nhận đăng ký nghỉ")
                    .setMessage("Đăng ký nghỉ trực ngày " + selectedLeaveDate + " với lý do: "
                            + (reason.isEmpty() ? "Việc cá nhân" : reason) + "?")
                    .setPositiveButton("Xác nhận", (dialog, which) -> {
                        JSONObject data = new JSONObject();
                        try {
                            if (doctor != null) data.put("doctorId", doctor.getId());
                            data.put("date", selectedLeaveDate);
                            data.put("available", false);
                            data.put("reason", reason.isEmpty() ? "Việc cá nhân" : reason);
                        } catch (JSONException ignored) {}

                        TcpClient.sendRequest("DOCTOR_LEAVE_SET", data, new TcpClient.ResponseCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {
                                if (isFinishing() || isDestroyed()) return;
                                Toast.makeText(DoctorScheduleActivity.this,
                                        "Đã gửi đăng ký nghỉ phép ngày " + selectedLeaveDate + " lên Server TCP!", Toast.LENGTH_LONG).show();
                                etLeaveDate.setText("");
                                etLeaveReason.setText("");
                            }

                            @Override
                            public void onError(String message) {
                                if (!isFinishing() && !isDestroyed()) {
                                    Toast.makeText(DoctorScheduleActivity.this, message, Toast.LENGTH_SHORT).show();
                                }
                            }
                        });
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        });
    }
}
