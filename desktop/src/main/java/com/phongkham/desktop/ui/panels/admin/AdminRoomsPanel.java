package com.phongkham.desktop.ui.panels.admin;

import com.phongkham.desktop.models.ClinicRoom;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

public class AdminRoomsPanel extends JPanel implements Refreshable {
    private final List<ClinicRoom> rooms = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã phòng", "Tên phòng", "Loại phòng", "Trạng thái"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public AdminRoomsPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel actions = UiTheme.wrapBar();
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JButton btnAdd = UiTheme.successButton("+ Thêm phòng");
        JButton btnDel = UiTheme.dangerButton("Xóa phòng");
        actions.add(btnRefresh);
        actions.add(btnAdd);
        actions.add(btnDel);
        add(UiTheme.pageHeader("Quản lý phòng khám vật lý", actions), BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshData());
        btnAdd.addActionListener(e -> addRoom());
        btnDel.addActionListener(e -> deleteSelected());
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("ROOM_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                rooms.clear();
                rooms.addAll(ClinicSocketService.readRooms(response.optJSONArray("data")));
                model.setRowCount(0);
                for (ClinicRoom r : rooms) {
                    model.addRow(new Object[]{r.getMaPhong(), r.getTenPhong(), r.getLoaiPhong(), r.getTrangThai()});
                }
            }

            @Override public void onError(String message) { UiTheme.showError(AdminRoomsPanel.this, message); }
        });
    }

    private void addRoom() {
        JTextField code = UiTheme.textField(12);
        JTextField name = UiTheme.textField(20);
        JTextField type = UiTheme.textField(16);
        type.setText("CLINIC");
        JPanel p = new JPanel(new GridLayout(3, 2, 8, 6));
        p.add(new JLabel("Mã phòng (vd P106):")); p.add(code);
        p.add(new JLabel("Tên phòng:")); p.add(name);
        p.add(new JLabel("Loại (CLINIC/PROCEDURE/SUPPORT):")); p.add(type);
        if (JOptionPane.showConfirmDialog(this, p, "Thêm phòng mới", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        if (code.getText().trim().isEmpty() || name.getText().trim().isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập mã và tên phòng!");
            return;
        }
        JSONObject req = new JSONObject();
        req.put("code", code.getText().trim());
        req.put("name", name.getText().trim());
        req.put("type", type.getText().trim().isEmpty() ? "CLINIC" : type.getText().trim());
        req.put("status", "ACTIVE");
        req.put("capacity", 3);
        TcpClient.sendRequest("ROOM_SAVE", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(AdminRoomsPanel.this, "Đã lưu phòng thành công!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(AdminRoomsPanel.this, message); }
        });
    }

    private void deleteSelected() {
        int r = table.getSelectedRow();
        if (r < 0 || r >= rooms.size()) { UiTheme.showError(this, "Vui lòng chọn một phòng."); return; }
        ClinicRoom room = rooms.get(r);
        if (!UiTheme.confirm(this, "Xóa phòng", "Xóa phòng " + room.getMaPhong() + " (" + room.getTenPhong() + ")?")) return;
        JSONObject req = new JSONObject();
        req.put("code", room.getMaPhong());
        TcpClient.sendRequest("ROOM_DELETE", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(AdminRoomsPanel.this, "Đã xóa phòng!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(AdminRoomsPanel.this, message); }
        });
    }
}
