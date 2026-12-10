package com.phongkham.app.activities.doctor;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.models.Doctor;
import com.phongkham.app.models.TimeSlot;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.utils.DateTimeUtils;
import com.phongkham.app.utils.SessionManager;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class DoctorSlotToggleActivity extends AppCompatActivity {
    private SessionManager sessionManager;

    private ImageView ivBack;
    private EditText etToggleDate;
    private Button btnCloseAllDay, btnOpenAllDay, btnAddCustomSlot;
    private TextView tvToggleSummary;
    private RecyclerView rvToggleSlots;

    private Doctor currentDoctor;
    private String selectedDate = "";
    private List<TimeSlot> slotList = new ArrayList<>();
    private SlotToggleAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_doctor_slot_toggle);

        sessionManager = new SessionManager(this);
        selectedDate = DateTimeUtils.getToday();

        initViews();
        loadDoctorProfile();
        setupDatePicker();
        setupActions();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        etToggleDate = findViewById(R.id.etToggleDate);
        btnCloseAllDay = findViewById(R.id.btnCloseAllDay);
        btnOpenAllDay = findViewById(R.id.btnOpenAllDay);
        btnAddCustomSlot = findViewById(R.id.btnAddCustomSlot);
        tvToggleSummary = findViewById(R.id.tvToggleSummary);
        rvToggleSlots = findViewById(R.id.rvToggleSlots);

        ivBack.setOnClickListener(v -> finish());
        etToggleDate.setText(selectedDate);
        rvToggleSlots.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadDoctorProfile() {
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<Doctor>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                if (isFinishing() || isDestroyed()) return;
                for (Doctor d : rows) {
                    if (d.getUserId() == sessionManager.getUserId()) {
                        currentDoctor = d;
                        break;
                    }
                }
                if (currentDoctor == null && !rows.isEmpty()) currentDoctor = rows.get(0);
                loadSlots();
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(DoctorSlotToggleActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setupDatePicker() {
        etToggleDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                Calendar cal = Calendar.getInstance();
                cal.set(year, month, dayOfMonth);
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                selectedDate = sdf.format(cal.getTime());
                etToggleDate.setText(selectedDate);
                loadSlots();
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
            dialog.show();
        });
    }

    private void loadSlots() {
        JSONObject data = new JSONObject();
        try {
            if (currentDoctor != null) data.put("doctorId", currentDoctor.getId());
            data.put("date", selectedDate);
        } catch (JSONException ignored) {}

        TcpClient.sendRequest("DOCTOR_DAY_SLOTS_LIST", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                boolean isOnLeave = response.optBoolean("isOnLeave", false);
                slotList = ClinicSocketService.readTimeSlots(response.optJSONArray("data"));

                if (isOnLeave) {
                    tvToggleSummary.setText("⚠️ Ngày " + selectedDate + " đang TẠM ĐÓNG NHẬN BỆNH (Nghỉ phép).");
                } else {
                    tvToggleSummary.setText("Đang quản lý ca khám ngày " + selectedDate + " (" + slotList.size() + " khung giờ):");
                }
                adapter = new SlotToggleAdapter();
                rvToggleSlots.setAdapter(adapter);
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(DoctorSlotToggleActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setupActions() {
        btnCloseAllDay.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Tạm đóng cả ngày")
                    .setMessage("Bạn có chắc muốn đóng nhận bệnh toàn bộ ca ngày " + selectedDate + "?")
                    .setPositiveButton("Đồng ý đóng", (dialog, which) ->
                            sendSlotToggle("DAY", null, false, "Đã tạm đóng nhận khám ngày " + selectedDate))
                    .setNegativeButton("Hủy", null)
                    .show();
        });

        btnOpenAllDay.setOnClickListener(v ->
                sendSlotToggle("DAY", null, true, "Đã mở lại toàn bộ ca khám ngày " + selectedDate));

        btnAddCustomSlot.setOnClickListener(v -> {
            Calendar mcurrentTime = Calendar.getInstance();
            TimePickerDialog timePicker = new TimePickerDialog(this, (view, selectedHour, selectedMinute) -> {
                String startTime = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute);
                int endMinute = (selectedMinute + 30) % 60;
                int endHour = selectedHour + ((selectedMinute + 30) / 60);
                String endTime = String.format(Locale.getDefault(), "%02d:%02d", endHour, endMinute);
                String customSlotTime = startTime + " - " + endTime;
                sendSlotToggle("ADD_CUSTOM", customSlotTime, true, "Đã thêm giờ khám lẻ: " + customSlotTime);
            }, mcurrentTime.get(Calendar.HOUR_OF_DAY), mcurrentTime.get(Calendar.MINUTE), true);
            timePicker.setTitle("Chọn giờ bắt đầu khám lẻ");
            timePicker.show();
        });
    }

    private void sendSlotToggle(String mode, String slotTime, boolean available, String successMsg) {
        JSONObject data = new JSONObject();
        try {
            if (currentDoctor != null) data.put("doctorId", currentDoctor.getId());
            data.put("date", selectedDate);
            data.put("mode", mode);
            if (slotTime != null) data.put("slotTime", slotTime);
            data.put("available", available);
        } catch (JSONException ignored) {}

        TcpClient.sendRequest("DOCTOR_SLOT_TOGGLE", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                if (successMsg != null) {
                    Toast.makeText(DoctorSlotToggleActivity.this, successMsg, Toast.LENGTH_SHORT).show();
                }
                loadSlots();
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(DoctorSlotToggleActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    class SlotToggleAdapter extends RecyclerView.Adapter<SlotToggleAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_doctor_slot_toggle, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            TimeSlot slot = slotList.get(position);
            holder.tvSlotTime.setText(slot.getSlotTime());

            boolean isAvail = slot.isAvailable();
            holder.switchSlotAvailability.setOnCheckedChangeListener(null);
            holder.switchSlotAvailability.setChecked(isAvail);

            if (isAvail) {
                holder.tvSlotStatusText.setText("Đang mở nhận bệnh (Đã đặt: " + slot.getBookedPatients() + "/3)");
                holder.tvSlotStatusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            } else {
                holder.tvSlotStatusText.setText("Đã tạm đóng (Không nhận đặt lịch)");
                holder.tvSlotStatusText.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            }

            holder.switchSlotAvailability.setOnCheckedChangeListener((buttonView, isChecked) -> {
                slot.setAvailable(isChecked);
                if (isChecked) {
                    holder.tvSlotStatusText.setText("Đang mở nhận bệnh (Đã đặt: " + slot.getBookedPatients() + "/3)");
                    holder.tvSlotStatusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                } else {
                    holder.tvSlotStatusText.setText("Đã tạm đóng (Không nhận đặt lịch)");
                    holder.tvSlotStatusText.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                }
                sendSlotToggle("SLOT", slot.getSlotTime(), isChecked, null);
            });
        }

        @Override
        public int getItemCount() {
            return slotList.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvSlotTime, tvSlotStatusText;
            SwitchCompat switchSlotAvailability;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvSlotTime = itemView.findViewById(R.id.tvSlotTime);
                tvSlotStatusText = itemView.findViewById(R.id.tvSlotStatusText);
                switchSlotAvailability = itemView.findViewById(R.id.switchSlotAvailability);
            }
        }
    }
}
