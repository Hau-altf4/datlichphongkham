package com.phongkham.app.activities.patient;

import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.adapters.PrescriptionAdapter;
import com.phongkham.app.models.Appointment;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class MedicalRecordDetailActivity extends AppCompatActivity {
    private ImageView ivBack;
    private TextView tvRecordCode, tvRecordDoctor, tvRecordDate, tvSymptomsDetail, tvDiagnosisDetail, tvTestsDetail, tvDoctorNotes, tvFollowUpDate;
    private RecyclerView rvPrescription;
    private Button btnDownloadRecordFile;

    private Appointment appointment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medical_record_detail);

        appointment = (Appointment) getIntent().getSerializableExtra("appointment");

        initViews();
        loadMedicalRecord();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvRecordCode = findViewById(R.id.tvRecordCode);
        tvRecordDoctor = findViewById(R.id.tvRecordDoctor);
        tvRecordDate = findViewById(R.id.tvRecordDate);
        tvSymptomsDetail = findViewById(R.id.tvSymptomsDetail);
        tvDiagnosisDetail = findViewById(R.id.tvDiagnosisDetail);
        tvTestsDetail = findViewById(R.id.tvTestsDetail);
        tvDoctorNotes = findViewById(R.id.tvDoctorNotes);
        tvFollowUpDate = findViewById(R.id.tvFollowUpDate);
        rvPrescription = findViewById(R.id.rvPrescription);
        btnDownloadRecordFile = findViewById(R.id.btnDownloadRecordFile);

        ivBack.setOnClickListener(v -> finish());
        rvPrescription.setLayoutManager(new LinearLayoutManager(this));
        if (btnDownloadRecordFile != null) {
            btnDownloadRecordFile.setOnClickListener(v -> downloadRecordFileOverTcp());
        }
    }

    private void loadMedicalRecord() {
        if (appointment == null) return;

        tvRecordCode.setText("Mã khám: " + appointment.getAppointmentCode());
        tvRecordDoctor.setText("Bác sĩ khám: " + appointment.getDoctorName() + " (" + appointment.getSpecialtyName() + ")");
        tvRecordDate.setText("Ngày khám: " + appointment.getAppointmentDate() + " (" + appointment.getTimeSlot() + ")");

        rvPrescription.setAdapter(new PrescriptionAdapter(this, new ArrayList<>()));
        tvSymptomsDetail.setText("Triệu chứng: " + appointment.getSymptoms());
        ClinicSocketService.appointmentAction("GET_MEDICAL_RECORD", appointment.getId(), null, null,
                new TcpClient.ResponseCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        JSONObject record = response.optJSONObject("data");
                        if (record == null || isFinishing()) return;
                        tvSymptomsDetail.setText("Triệu chứng: " + record.optString("symptoms", appointment.getSymptoms()));
                        tvDiagnosisDetail.setText("Chẩn đoán: " + record.optString("diagnosis"));
                        tvTestsDetail.setText("Chỉ định: " + record.optString("tests"));
                        tvDoctorNotes.setText("Lời dặn bác sĩ: " + record.optString("notes"));
                        tvFollowUpDate.setText("Tái khám: " + record.optString("followUpDate"));
                        rvPrescription.setAdapter(new PrescriptionAdapter(MedicalRecordDetailActivity.this,
                                ClinicSocketService.readPrescription(record.optJSONArray("prescription"))));
                    }

                    @Override
                    public void onError(String message) {
                        tvDiagnosisDetail.setText(message);
                    }
                });
    }

    private void downloadRecordFileOverTcp() {
        if (appointment == null) return;
        btnDownloadRecordFile.setEnabled(false);
        btnDownloadRecordFile.setText("ĐANG NHẬN FILE QUA TCP SOCKET...");

        JSONObject req = new JSONObject();
        try { req.put("appointmentId", appointment.getId()); } catch (JSONException ignored) {}

        File exportDir = new File(getFilesDir(), "tcp_downloads");
        TcpClient.downloadFile("DOWNLOAD_RECORD_FILE", req, exportDir, new TcpClient.FileCallback() {
            @Override
            public void onSuccess(File file) {
                if (isFinishing() || isDestroyed()) return;
                btnDownloadRecordFile.setEnabled(true);
                btnDownloadRecordFile.setText("Tải Phiếu Khám (.TXT) Qua Socket TCP");

                String content = readFileText(file);
                new AlertDialog.Builder(MedicalRecordDetailActivity.this)
                        .setTitle("Đã nhận FILE qua TCP Socket")
                        .setMessage("Tên file: " + file.getName()
                                + "\nDung lượng: " + file.length() + " bytes"
                                + "\nLưu tại: " + file.getAbsolutePath()
                                + "\n\n--- NỘI DUNG FILE ---\n" + content)
                        .setPositiveButton("Đóng", null)
                        .show();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                btnDownloadRecordFile.setEnabled(true);
                btnDownloadRecordFile.setText("Tải Phiếu Khám (.TXT) Qua Socket TCP");
                Toast.makeText(MedicalRecordDetailActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static String readFileText(File file) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Exception e) {
            return "(Không thể đọc nội dung tệp)";
        }
        return sb.toString();
    }
}
