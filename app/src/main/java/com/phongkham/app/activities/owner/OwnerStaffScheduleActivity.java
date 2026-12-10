package com.phongkham.app.activities.owner;

import android.app.DatePickerDialog;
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
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.network.TcpClient;
import com.phongkham.app.utils.DateTimeUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class OwnerStaffScheduleActivity extends AppCompatActivity {
    private ImageView ivBack;
    private EditText etScheduleDate;
    private Button btnScheduleAll, btnScheduleDoctors, btnScheduleStaff, btnScheduleLeave;
    private TextView tvCountDoctorOnDuty, tvCountStaffOnDuty, tvCountStaffOnLeave;
    private RecyclerView rvStaffSchedule;

    private String selectedDate = "";
    private int currentFilter = 0; // 0: All, 1: Doctors, 2: Staff/Nurse, 3: Leave

    private static class ScheduleItem {
        String role;
        String name;
        String shiftTime;
        String room;
        String phone;
        String note;
        boolean isOnLeave;
    }

    private final List<ScheduleItem> allItems = new ArrayList<>();
    private final List<ScheduleItem> displayItems = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_owner_staff_schedule);

        selectedDate = DateTimeUtils.getToday();

        initViews();
        setupDatePicker();
        setupFilters();
        loadScheduleData();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        etScheduleDate = findViewById(R.id.etScheduleDate);
        btnScheduleAll = findViewById(R.id.btnScheduleAll);
        btnScheduleDoctors = findViewById(R.id.btnScheduleDoctors);
        btnScheduleStaff = findViewById(R.id.btnScheduleStaff);
        btnScheduleLeave = findViewById(R.id.btnScheduleLeave);

        tvCountDoctorOnDuty = findViewById(R.id.tvCountDoctorOnDuty);
        tvCountStaffOnDuty = findViewById(R.id.tvCountStaffOnDuty);
        tvCountStaffOnLeave = findViewById(R.id.tvCountStaffOnLeave);
        rvStaffSchedule = findViewById(R.id.rvStaffSchedule);

        ivBack.setOnClickListener(v -> finish());
        etScheduleDate.setText(selectedDate);
        rvStaffSchedule.setLayoutManager(new LinearLayoutManager(this));
    }

    private void setupDatePicker() {
        etScheduleDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                Calendar cal = Calendar.getInstance();
                cal.set(year, month, dayOfMonth);
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                selectedDate = sdf.format(cal.getTime());
                etScheduleDate.setText(selectedDate);
                loadScheduleData();
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
            dialog.show();
        });
    }

    private void setupFilters() {
        btnScheduleAll.setOnClickListener(v -> { currentFilter = 0; updateFilterButtons(); applyFilter(); });
        btnScheduleDoctors.setOnClickListener(v -> { currentFilter = 1; updateFilterButtons(); applyFilter(); });
        btnScheduleStaff.setOnClickListener(v -> { currentFilter = 2; updateFilterButtons(); applyFilter(); });
        btnScheduleLeave.setOnClickListener(v -> { currentFilter = 3; updateFilterButtons(); applyFilter(); });
    }

    private void updateFilterButtons() {
        btnScheduleAll.setBackgroundTintList(android.content.res.ColorStateList.valueOf(currentFilter == 0 ? 0xFF0284C7 : 0xFFF1F5F9));
        btnScheduleAll.setTextColor(currentFilter == 0 ? 0xFFFFFFFF : 0xFF334155);

        btnScheduleDoctors.setBackgroundTintList(android.content.res.ColorStateList.valueOf(currentFilter == 1 ? 0xFF0284C7 : 0xFFF1F5F9));
        btnScheduleDoctors.setTextColor(currentFilter == 1 ? 0xFFFFFFFF : 0xFF334155);

        btnScheduleStaff.setBackgroundTintList(android.content.res.ColorStateList.valueOf(currentFilter == 2 ? 0xFF0284C7 : 0xFFF1F5F9));
        btnScheduleStaff.setTextColor(currentFilter == 2 ? 0xFFFFFFFF : 0xFF334155);

        btnScheduleLeave.setBackgroundTintList(android.content.res.ColorStateList.valueOf(currentFilter == 3 ? 0xFF0284C7 : 0xFFF1F5F9));
        btnScheduleLeave.setTextColor(currentFilter == 3 ? 0xFFFFFFFF : 0xFF334155);
    }

    private void loadScheduleData() {
        JSONObject data = new JSONObject();
        try { data.put("date", selectedDate); } catch (JSONException ignored) {}

        TcpClient.sendRequest("OWNER_STAFF_SCHEDULE", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                allItems.clear();
                JSONArray rows = response.optJSONArray("data");
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject r = rows.optJSONObject(i);
                    if (r == null) continue;
                    ScheduleItem item = new ScheduleItem();
                    item.role = r.optString("role");
                    item.name = r.optString("name");
                    item.shiftTime = r.optString("shiftTime");
                    item.room = r.optString("room");
                    item.phone = r.optString("phone");
                    item.note = r.optString("note");
                    item.isOnLeave = r.optBoolean("isOnLeave");
                    allItems.add(item);
                }
                tvCountDoctorOnDuty.setText(response.optInt("doctorOnDuty", 0) + " bác sĩ");
                tvCountStaffOnDuty.setText(response.optInt("staffOnDuty", 0) + " nhân sự");
                tvCountStaffOnLeave.setText(response.optInt("onLeaveCount", 0) + " người");
                applyFilter();
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(OwnerStaffScheduleActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void applyFilter() {
        displayItems.clear();
        for (ScheduleItem item : allItems) {
            if (currentFilter == 1 && !"BÁC SĨ".equals(item.role)) continue;
            if (currentFilter == 2 && "BÁC SĨ".equals(item.role)) continue;
            if (currentFilter == 3 && !item.isOnLeave) continue;
            displayItems.add(item);
        }
        rvStaffSchedule.setAdapter(new StaffScheduleAdapter());
    }

    class StaffScheduleAdapter extends RecyclerView.Adapter<StaffScheduleAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_owner_staff_schedule, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            ScheduleItem item = displayItems.get(position);
            holder.tvStaffMemberName.setText(item.name);
            holder.tvStaffRoleBadge.setText(item.role);
            holder.tvStaffShiftType.setText(item.shiftTime);
            holder.tvStaffRoomAssigned.setText("📍 " + item.room);
            holder.tvStaffPhoneContact.setText("📞 " + item.phone);
            holder.tvStaffNoteOrReason.setText(item.note);

            if (item.isOnLeave) {
                holder.tvStaffScheduleStatus.setText("Nghỉ phép");
                holder.tvStaffScheduleStatus.setBackgroundColor(0xFFFEE2E2);
                holder.tvStaffScheduleStatus.setTextColor(0xFFDC2626);
                holder.tvStaffRoleBadge.setBackgroundColor(0xFFF3F4F6);
                holder.tvStaffRoleBadge.setTextColor(0xFF6B7280);
            } else {
                holder.tvStaffScheduleStatus.setText("Đang trực");
                holder.tvStaffScheduleStatus.setBackgroundColor(0xFFDCFCE7);
                holder.tvStaffScheduleStatus.setTextColor(0xFF16A34A);

                if ("BÁC SĨ".equals(item.role)) {
                    holder.tvStaffRoleBadge.setBackgroundColor(0xFFE0F2FE);
                    holder.tvStaffRoleBadge.setTextColor(0xFF0369A1);
                } else {
                    holder.tvStaffRoleBadge.setBackgroundColor(0xFFFEF3C7);
                    holder.tvStaffRoleBadge.setTextColor(0xFFD97706);
                }
            }
        }

        @Override
        public int getItemCount() {
            return displayItems.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvStaffRoleBadge, tvStaffShiftType, tvStaffScheduleStatus;
            TextView tvStaffMemberName, tvStaffRoomAssigned, tvStaffPhoneContact, tvStaffNoteOrReason;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvStaffRoleBadge = itemView.findViewById(R.id.tvStaffRoleBadge);
                tvStaffShiftType = itemView.findViewById(R.id.tvStaffShiftType);
                tvStaffScheduleStatus = itemView.findViewById(R.id.tvStaffScheduleStatus);
                tvStaffMemberName = itemView.findViewById(R.id.tvStaffMemberName);
                tvStaffRoomAssigned = itemView.findViewById(R.id.tvStaffRoomAssigned);
                tvStaffPhoneContact = itemView.findViewById(R.id.tvStaffPhoneContact);
                tvStaffNoteOrReason = itemView.findViewById(R.id.tvStaffNoteOrReason);
            }
        }
    }
}
