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
import com.phongkham.app.adapters.RoomAdapter;
import com.phongkham.app.models.ClinicRoom;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class AdminManageRoomsActivity extends AppCompatActivity {
    private ImageView btnBack;
    private TextView btnAddRoom, tvEmptyRooms;
    private RecyclerView rvRooms;

    private List<ClinicRoom> roomList = new ArrayList<>();
    private RoomAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_manage_rooms);

        initViews();
        loadRooms();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnAddRoom = findViewById(R.id.btnAddRoom);
        tvEmptyRooms = findViewById(R.id.tvEmptyRooms);
        rvRooms = findViewById(R.id.rvRooms);

        rvRooms.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadRooms() {
        TcpClient.sendRequest("ROOM_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                roomList = ClinicSocketService.readRooms(response.optJSONArray("data"));
                if (roomList.isEmpty()) {
                    tvEmptyRooms.setVisibility(View.VISIBLE);
                    rvRooms.setVisibility(View.GONE);
                } else {
                    tvEmptyRooms.setVisibility(View.GONE);
                    rvRooms.setVisibility(View.VISIBLE);

                    adapter = new RoomAdapter(AdminManageRoomsActivity.this, roomList, room -> {
                        new AlertDialog.Builder(AdminManageRoomsActivity.this)
                                .setTitle("Xóa phòng khám")
                                .setMessage("Bạn có chắc muốn xóa phòng " + room.getMaPhong() + " (" + room.getTenPhong() + ")?")
                                .setPositiveButton("Xóa", (dialog, which) -> deleteRoomOverTcp(room.getMaPhong()))
                                .setNegativeButton("Hủy", null)
                                .show();
                    });
                    rvRooms.setAdapter(adapter);
                }
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminManageRoomsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void deleteRoomOverTcp(String code) {
        JSONObject data = new JSONObject();
        try { data.put("code", code); } catch (JSONException ignored) {}
        TcpClient.sendRequest("ROOM_DELETE", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(AdminManageRoomsActivity.this, "Đã xóa phòng khám!", Toast.LENGTH_SHORT).show();
                loadRooms();
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminManageRoomsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());
        btnAddRoom.setOnClickListener(v -> showAddRoomDialog());
    }

    private void showAddRoomDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Thêm phòng khám vật lý mới");

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_room, null);
        EditText etRoomCode = view.findViewById(R.id.etRoomCode);
        EditText etRoomName = view.findViewById(R.id.etRoomName);
        EditText etRoomType = view.findViewById(R.id.etRoomType);
        builder.setView(view);

        builder.setPositiveButton("Thêm phòng", (dialog, which) -> {
            String code = etRoomCode.getText().toString().trim();
            String name = etRoomName.getText().toString().trim();
            String type = etRoomType.getText().toString().trim();

            if (code.isEmpty() || name.isEmpty()) {
                Toast.makeText(AdminManageRoomsActivity.this, "Vui lòng nhập mã và tên phòng!", Toast.LENGTH_SHORT).show();
                return;
            }

            JSONObject data = new JSONObject();
            try {
                data.put("code", code);
                data.put("name", name);
                data.put("type", type.isEmpty() ? "CLINIC" : type);
                data.put("status", "ACTIVE");
                data.put("capacity", 3);
            } catch (JSONException ignored) {}

            TcpClient.sendRequest("ROOM_SAVE", data, new TcpClient.ResponseCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(AdminManageRoomsActivity.this, "Thêm phòng thành công!", Toast.LENGTH_SHORT).show();
                    loadRooms();
                }

                @Override
                public void onError(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(AdminManageRoomsActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });

        builder.setNegativeButton("Hủy", null);
        builder.show();
    }
}
