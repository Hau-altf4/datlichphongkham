package com.phongkham.desktop.ui.panels.admin;

import com.phongkham.desktop.models.User;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

public class AdminUsersPanel extends JPanel implements Refreshable {
    private final List<User> users = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Họ tên", "Email", "SĐT", "Vai trò", "Trạng thái"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public AdminUsersPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel actions = UiTheme.wrapBar();
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JButton btnLock = UiTheme.warningButton("Khóa / Mở khóa tài khoản");
        JButton btnRole = UiTheme.primaryButton("Đổi vai trò (Owner)");
        actions.add(btnRefresh);
        actions.add(btnLock);
        actions.add(btnRole);
        add(UiTheme.pageHeader("Quản lý tài khoản hệ thống", actions), BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshData());
        btnLock.addActionListener(e -> toggleLock());
        btnRole.addActionListener(e -> changeRole());
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("ACCOUNT_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                users.clear();
                users.addAll(ClinicSocketService.readUsers(response.optJSONArray("data")));
                model.setRowCount(0);
                for (User u : users) {
                    model.addRow(new Object[]{
                            u.getId(),
                            u.getFullName(),
                            u.getEmail(),
                            u.getPhone(),
                            DateTimeUtils.getRoleVietnamese(u.getRole()) + " (" + u.getRole() + ")",
                            u.isLocked() ? "ĐÃ KHÓA" : "Hoạt động"
                    });
                }
            }

            @Override public void onError(String message) { UiTheme.showError(AdminUsersPanel.this, message); }
        });
    }

    private User selected() {
        int r = table.getSelectedRow();
        return (r >= 0 && r < users.size()) ? users.get(r) : null;
    }

    private void toggleLock() {
        User u = selected();
        if (u == null) { UiTheme.showError(this, "Vui lòng chọn một tài khoản."); return; }
        boolean willLock = !u.isLocked();
        if (!UiTheme.confirm(this, willLock ? "Khóa tài khoản" : "Mở khóa tài khoản",
                (willLock ? "KHÓA" : "MỞ KHÓA") + " tài khoản " + u.getFullName() + " (" + u.getRole() + ")?")) return;
        JSONObject req = new JSONObject();
        req.put("accountId", u.getId());
        req.put("locked", willLock);
        TcpClient.sendRequest("ACCOUNT_SET_LOCK", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(AdminUsersPanel.this, (willLock ? "Đã khóa" : "Đã mở khóa") + " tài khoản thành công!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(AdminUsersPanel.this, message); }
        });
    }

    private void changeRole() {
        User u = selected();
        if (u == null) { UiTheme.showError(this, "Vui lòng chọn một tài khoản."); return; }
        String[] roles = {"PATIENT", "DOCTOR", "STAFF", "NURSE", "ACCOUNTANT", "HR_MANAGER", "OPS_MANAGER", "FACILITY", "ADMIN"};
        JComboBox<String> cbo = UiTheme.comboBox(roles);
        cbo.setSelectedItem(u.getRole());
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        p.add(new JLabel("Vai trò mới cho " + u.getFullName() + ":"));
        p.add(cbo);
        if (JOptionPane.showConfirmDialog(this, p, "Đổi vai trò", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        JSONObject req = new JSONObject();
        req.put("accountId", u.getId());
        req.put("role", cbo.getSelectedItem());
        TcpClient.sendRequest("ACCOUNT_SET_ROLE", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(AdminUsersPanel.this, "Đã cập nhật vai trò!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(AdminUsersPanel.this, message); }
        });
    }
}
