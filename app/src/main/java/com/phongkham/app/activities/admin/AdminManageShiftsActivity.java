package com.phongkham.app.activities.admin;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.adapters.ShiftAdapter;
import com.phongkham.app.models.ShiftAssignment;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.utils.DateTimeUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class AdminManageShiftsActivity extends AppCompatActivity {
    private ImageView btnBack;
    private TextView btnAddShift, tvEmptyShifts;
    private RecyclerView rvShifts;

    private List<ShiftAssignment> shiftList = new ArrayList<>();
    private ShiftAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_manage_shifts);

        initViews();
        loadShifts();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnAddShift = findViewById(R.id.btnAddShift);
        tvEmptyShifts = findViewById(R.id.tvEmptyShifts);
        rvShifts = findViewById(R.id.rvShifts);

        rvShifts.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadShifts() {
        JSONObject data = new JSONObject();
        try { data.put("date", DateTimeUtils.getToday()); } catch (JSONException ignored) {}

        TcpClient.sendRequest("ADMIN_SHIFT_LIST", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                shiftList = ClinicSocketService.readShifts(response.optJSONArray("data"));
                if (shiftList.isEmpty()) {
                    tvEmptyShifts.setVisibility(View.VISIBLE);
                    rvShifts.setVisibility(View.GONE);
                } else {
                    tvEmptyShifts.setVisibility(View.GONE);
                    rvShifts.setVisibility(View.VISIBLE);

                    adapter = new ShiftAdapter(AdminManageShiftsActivity.this, shiftList, shift -> {
                        new AlertDialog.Builder(AdminManageShiftsActivity.this)
                                .setTitle("Xóa ca phân công")
                                .setMessage("Bạn có chắc muốn xóa ca làm của " + shift.getTenBacSi() + " tại " + shift.getTenPhong() + "?")
                                .setPositiveButton("Xóa", (dialog, which) -> deleteShiftOverTcp(shift.getId()))
                                .setNegativeButton("Hủy", null)
                                .show();
                    });
                    rvShifts.setAdapter(adapter);
                }
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminManageShiftsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void deleteShiftOverTcp(int id) {
        JSONObject data = new JSONObject();
        try { data.put("id", id); } catch (JSONException ignored) {}
        TcpClient.sendRequest("ADMIN_SHIFT_DELETE", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(AdminManageShiftsActivity.this, "Đã xóa ca phân công!", Toast.LENGTH_SHORT).show();
                loadShifts();
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminManageShiftsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());
        btnAddShift.setOnClickListener(v -> showAddShiftDialog());
    }

    private void showAddShiftDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Phân ca trực & Phân công Y tá");

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_shift, null);
        EditText etShiftName = view.findViewById(R.id.etShiftName);
        EditText etShiftDate = view.findViewById(R.id.etShiftDate);
        EditText etStartTime = view.findViewById(R.id.etStartTime);
        EditText etEndTime = view.findViewById(R.id.etEndTime);
        EditText etShiftRoomCode = view.findViewById(R.id.etShiftRoomCode);
        EditText etShiftDoctorName = view.findViewById(R.id.etShiftDoctorName);
        EditText etShiftNurseName = view.findViewById(R.id.etShiftNurseName);

        etShiftDate.setText(DateTimeUtils.getToday());
        etStartTime.setText("07:30");
        etEndTime.setText("11:30");

        builder.setView(view);

        builder.setPositiveButton("Lưu phân ca", (dialog, which) -> {
            String name = etShiftName.getText().toString().trim();
            String date = etShiftDate.getText().toString().trim();
            String start = etStartTime.getText().toString().trim();
            String end = etEndTime.getText().toString().trim();
            String room = etShiftRoomCode.getText().toString().trim();
            String doctor = etShiftDoctorName.getText().toString().trim();
            String nurse = etShiftNurseName.getText().toString().trim();

            if (name.isEmpty() || date.isEmpty() || doctor.isEmpty()) {
                Toast.makeText(AdminManageShiftsActivity.this, "Vui lòng nhập đầy đủ thông tin ca trực!", Toast.LENGTH_SHORT).show();
                return;
            }

            JSONObject data = new JSONObject();
            try {
                data.put("maCa", name);
                data.put("ngayLam", date);
                data.put("gioBatDau", start);
                data.put("gioKetThuc", end);
                data.put("maPhong", room.contains("-") ? room.split("-")[0].trim() : (room.isEmpty() ? "P101" : room));
                data.put("tenPhong", room.isEmpty() ? "P101" : room);
                data.put("tenBacSi", doctor);
                data.put("tenYTa", nurse.isEmpty() ? "ĐD. Phụ trách chung" : nurse);
            } catch (JSONException ignored) {}

            TcpClient.sendRequest("ADMIN_SHIFT_SAVE", data, new TcpClient.ResponseCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(AdminManageShiftsActivity.this, "Phân ca làm việc thành công!", Toast.LENGTH_SHORT).show();
                    loadShifts();
                }

                @Override
                public void onError(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(AdminManageShiftsActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });

        builder.setNegativeButton("Hủy", null);
        builder.show();
    }
}
