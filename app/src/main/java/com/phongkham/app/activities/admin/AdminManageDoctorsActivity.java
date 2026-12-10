package com.phongkham.app.activities.admin;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.adapters.DoctorAdapter;
import com.phongkham.app.models.Doctor;
import com.phongkham.app.models.Specialty;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class AdminManageDoctorsActivity extends AppCompatActivity {
    private ImageView ivBack;
    private TextView tvAdminDoctorCount;
    private Button btnAddNewDoctor;
    private RecyclerView rvAdminDoctors;

    private List<Doctor> doctorList = new ArrayList<>();
    private List<Specialty> specialtyList = new ArrayList<>();
    private DoctorAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_manage_doctors);

        initViews();
        loadSpecialties();
        loadDoctors();
        setupListeners();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvAdminDoctorCount = findViewById(R.id.tvAdminDoctorCount);
        btnAddNewDoctor = findViewById(R.id.btnAddNewDoctor);
        rvAdminDoctors = findViewById(R.id.rvAdminDoctors);

        ivBack.setOnClickListener(v -> finish());
        rvAdminDoctors.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadSpecialties() {
        ClinicSocketService.listSpecialties(new ClinicSocketService.CatalogCallback<Specialty>() {
            @Override
            public void onLoaded(List<Specialty> rows) {
                specialtyList = rows;
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void loadDoctors() {
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<Doctor>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                if (isFinishing() || isDestroyed()) return;
                doctorList = rows;
                tvAdminDoctorCount.setText("Danh sách bác sĩ trực thuộc phòng khám (" + doctorList.size() + "):");
                adapter = new DoctorAdapter(AdminManageDoctorsActivity.this, doctorList, new DoctorAdapter.OnDoctorClickListener() {
                    @Override
                    public void onDoctorClick(Doctor doctor) {
                        showDoctorOptions(doctor);
                    }

                    @Override
                    public void onBookClick(Doctor doctor) {
                        showDoctorOptions(doctor);
                    }
                });
                rvAdminDoctors.setAdapter(adapter);
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminManageDoctorsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showDoctorOptions(Doctor doctor) {
        String[] options = {"Sửa thông tin bác sĩ", "Xóa bác sĩ khỏi phòng khám", "Đóng"};
        new AlertDialog.Builder(this)
                .setTitle(doctor.getFullName() + " (" + doctor.getSpecialtyName() + ")")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        showEditDoctorDialog(doctor);
                    } else if (which == 1) {
                        handleDeleteDoctor(doctor);
                    }
                })
                .show();
    }

    private void handleDeleteDoctor(Doctor doctor) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa bác sĩ")
                .setMessage("Bạn có chắc chắn muốn xóa " + doctor.getFullName() + " khỏi danh sách?")
                .setPositiveButton("Xóa", (dialog, which) -> {
                    JSONObject data = new JSONObject();
                    try { data.put("id", doctor.getId()); } catch (JSONException ignored) {}
                    TcpClient.sendRequest("DOCTOR_DELETE", data, new TcpClient.ResponseCallback() {
                        @Override
                        public void onSuccess(JSONObject response) {
                            if (isFinishing() || isDestroyed()) return;
                            Toast.makeText(AdminManageDoctorsActivity.this, "Đã xóa bác sĩ thành công!", Toast.LENGTH_SHORT).show();
                            loadDoctors();
                        }

                        @Override
                        public void onError(String message) {
                            if (!isFinishing() && !isDestroyed()) {
                                Toast.makeText(AdminManageDoctorsActivity.this, message, Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void setupListeners() {
        btnAddNewDoctor.setOnClickListener(v -> showAddDoctorDialog());
    }

    private void showAddDoctorDialog() {
        if (specialtyList.isEmpty()) {
            Toast.makeText(this, "Đang tải danh sách chuyên khoa từ Server TCP...", Toast.LENGTH_SHORT).show();
            loadSpecialties();
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Thêm Bác Sĩ Mới");

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_doctor, null);
        EditText etDocName = view.findViewById(R.id.etDocName);
        Spinner spinnerDocSpecialty = view.findViewById(R.id.spinnerDocSpecialty);
        EditText etDocDegree = view.findViewById(R.id.etDocDegree);
        EditText etDocExp = view.findViewById(R.id.etDocExp);
        EditText etDocFee = view.findViewById(R.id.etDocFee);
        EditText etDocBio = view.findViewById(R.id.etDocBio);

        List<String> specNames = new ArrayList<>();
        for (Specialty s : specialtyList) specNames.add(s.getName());
        spinnerDocSpecialty.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, specNames));

        builder.setView(view);
        builder.setPositiveButton("Lưu Bác Sĩ", (dialog, which) -> {
            String name = etDocName.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, "Họ tên bác sĩ không được để trống!", Toast.LENGTH_SHORT).show();
                return;
            }
            Specialty selSpec = specialtyList.get(spinnerDocSpecialty.getSelectedItemPosition());
            int exp = 5;
            try { exp = Integer.parseInt(etDocExp.getText().toString().trim()); } catch (Exception ignored) {}
            double fee = 200000;
            try { fee = Double.parseDouble(etDocFee.getText().toString().trim()); } catch (Exception ignored) {}

            saveDoctorOverTcp(0, name, selSpec.getId(), etDocDegree.getText().toString().trim(),
                    exp, fee, etDocBio.getText().toString().trim(), "Thêm bác sĩ thành công!");
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void showEditDoctorDialog(Doctor doctor) {
        if (specialtyList.isEmpty()) {
            Toast.makeText(this, "Đang tải danh sách chuyên khoa từ Server TCP...", Toast.LENGTH_SHORT).show();
            loadSpecialties();
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Sửa Bác Sĩ: " + doctor.getFullName());

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_doctor, null);
        EditText etDocName = view.findViewById(R.id.etDocName);
        Spinner spinnerDocSpecialty = view.findViewById(R.id.spinnerDocSpecialty);
        EditText etDocDegree = view.findViewById(R.id.etDocDegree);
        EditText etDocExp = view.findViewById(R.id.etDocExp);
        EditText etDocFee = view.findViewById(R.id.etDocFee);
        EditText etDocBio = view.findViewById(R.id.etDocBio);

        etDocName.setText(doctor.getFullName());
        etDocDegree.setText(doctor.getDegree());
        etDocExp.setText(String.valueOf(doctor.getExperienceYears()));
        etDocFee.setText(String.valueOf((int) doctor.getConsultationFee()));
        etDocBio.setText(doctor.getBio());

        List<String> specNames = new ArrayList<>();
        int selIdx = 0;
        for (int i = 0; i < specialtyList.size(); i++) {
            specNames.add(specialtyList.get(i).getName());
            if (specialtyList.get(i).getId() == doctor.getSpecialtyId()) selIdx = i;
        }
        spinnerDocSpecialty.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, specNames));
        spinnerDocSpecialty.setSelection(selIdx);

        builder.setView(view);
        builder.setPositiveButton("Cập nhật", (dialog, which) -> {
            Specialty selSpec = specialtyList.get(spinnerDocSpecialty.getSelectedItemPosition());
            int exp = doctor.getExperienceYears();
            try { exp = Integer.parseInt(etDocExp.getText().toString().trim()); } catch (Exception ignored) {}
            double fee = doctor.getConsultationFee();
            try { fee = Double.parseDouble(etDocFee.getText().toString().trim()); } catch (Exception ignored) {}

            saveDoctorOverTcp(doctor.getId(), etDocName.getText().toString().trim(), selSpec.getId(),
                    etDocDegree.getText().toString().trim(), exp, fee, etDocBio.getText().toString().trim(),
                    "Cập nhật thành công!");
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void saveDoctorOverTcp(int id, String name, int specialtyId, String degree,
                                   int exp, double fee, String bio, String successMsg) {
        JSONObject data = new JSONObject();
        try {
            if (id > 0) data.put("id", id);
            data.put("fullName", name);
            data.put("specialtyId", specialtyId);
            data.put("degree", degree);
            data.put("experienceYears", exp);
            data.put("consultationFee", fee);
            data.put("bio", bio);
        } catch (JSONException ignored) {}

        TcpClient.sendRequest("DOCTOR_SAVE", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(AdminManageDoctorsActivity.this, successMsg, Toast.LENGTH_SHORT).show();
                loadDoctors();
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminManageDoctorsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}
