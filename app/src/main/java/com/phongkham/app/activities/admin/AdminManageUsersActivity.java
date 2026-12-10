package com.phongkham.app.activities.admin;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.phongkham.app.R;
import com.phongkham.app.adapters.UserAdapter;
import com.phongkham.app.models.User;
import com.phongkham.app.network.ClinicSocketService;
import com.phongkham.app.network.TcpClient;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class AdminManageUsersActivity extends AppCompatActivity {
    private ImageView ivBack;
    private TextView tvUserCount;
    private RecyclerView rvAdminUsers;

    private List<User> userList = new ArrayList<>();
    private UserAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_manage_users);

        initViews();
        loadUsers();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvUserCount = findViewById(R.id.tvUserCount);
        rvAdminUsers = findViewById(R.id.rvAdminUsers);

        ivBack.setOnClickListener(v -> finish());
        rvAdminUsers.setLayoutManager(new LinearLayoutManager(this));
    }

    private void loadUsers() {
        TcpClient.sendRequest("ACCOUNT_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                userList = ClinicSocketService.readUsers(response.optJSONArray("data"));
                tvUserCount.setText("Danh sách tài khoản hệ thống (" + userList.size() + " users):");
                adapter = new UserAdapter(AdminManageUsersActivity.this, userList, user -> {
                    boolean willLock = !user.isLocked();
                    new AlertDialog.Builder(AdminManageUsersActivity.this)
                            .setTitle(willLock ? "Khóa tài khoản" : "Mở khóa tài khoản")
                            .setMessage("Bạn có chắc chắn muốn " + (willLock ? "KHÓA" : "MỞ KHÓA") + " tài khoản của: "
                                    + user.getFullName() + " (" + user.getRole() + ")?")
                            .setPositiveButton("Xác nhận", (dialog, which) -> toggleUserLock(user, willLock))
                            .setNegativeButton("Hủy", null)
                            .show();
                });
                rvAdminUsers.setAdapter(adapter);
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminManageUsersActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void toggleUserLock(User user, boolean willLock) {
        JSONObject data = new JSONObject();
        try {
            data.put("accountId", user.getId());
            data.put("locked", willLock);
        } catch (JSONException ignored) {}

        TcpClient.sendRequest("ACCOUNT_SET_LOCK", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(AdminManageUsersActivity.this,
                        (willLock ? "Đã khóa" : "Đã mở khóa") + " tài khoản thành công!", Toast.LENGTH_SHORT).show();
                loadUsers();
            }

            @Override
            public void onError(String message) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(AdminManageUsersActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}
