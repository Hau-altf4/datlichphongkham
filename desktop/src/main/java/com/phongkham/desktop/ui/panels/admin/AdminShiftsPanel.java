package com.phongkham.desktop.ui.panels.admin;

import com.phongkham.desktop.models.ShiftAssignment;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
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

public class AdminShiftsPanel extends JPanel implements Refreshable {
    private final JTextField txtDate = UiTheme.textField(10);
    private final List<ShiftAssignment> shifts = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Mã ca", "Ngày làm", "Giờ", "Phòng", "Bác sĩ", "Phụ tá", "Trạng thái"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public AdminShiftsPanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtDate.setText(DateTimeUtils.getTodayDisplay());

        JPanel actions = UiTheme.wrapBar();
        actions.add(new JLabel("Ngày:"));
        actions.add(txtDate);
        JButton btnRefresh = UiTheme.secondaryButton("Tải");
        JButton btnAdd = UiTheme.successButton("+ Phân ca mới");
        JButton btnDel = UiTheme.dangerButton("Xóa ca");
        actions.add(btnRefresh);
        actions.add(btnAdd);
        actions.add(btnDel);
        add(UiTheme.pageHeader("Quản lý phân ca trực & Phụ tá", actions), BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshData());
        txtDate.addActionListener(e -> refreshData());
        btnAdd.addActionListener(e -> addShift());
        btnDel.addActionListener(e -> deleteSelected());
    }

    @Override
    public void refreshData() {
        JSONObject req = new JSONObject();
        req.put("date", DateTimeUtils.toApiDate(txtDate.getText()));
        TcpClient.sendRequest("ADMIN_SHIFT_LIST", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                shifts.clear();
                shifts.addAll(ClinicSocketService.readShifts(response.optJSONArray("data")));
                model.setRowCount(0);
                for (ShiftAssignment s : shifts) {
                    model.addRow(new Object[]{
                            s.getId(), s.getMaCa(), DateTimeUtils.formatDate(s.getNgayLam()),
                            s.getGioBatDau() + " - " + s.getGioKetThuc(),
                            s.getTenPhong(), s.getTenBacSi(), s.getTenYTa(), s.getTrangThai()
                    });
                }
            }

            @Override public void onError(String message) { UiTheme.showError(AdminShiftsPanel.this, message); }
        });
    }

    private void addShift() {
        JTextField maCa = UiTheme.textField(12); maCa.setText("CA_SANG");
        JTextField date = UiTheme.textField(12); date.setText(txtDate.getText().trim());
        JTextField start = UiTheme.textField(8); start.setText("07:30");
        JTextField end = UiTheme.textField(8); end.setText("11:30");
        JTextField room = UiTheme.textField(12); room.setText("P101");
        JTextField doctor = UiTheme.textField(18);
        JTextField nurse = UiTheme.textField(18);
        JPanel p = new JPanel(new GridLayout(7, 2, 8, 6));
        p.add(new JLabel("Mã ca:")); p.add(maCa);
        p.add(new JLabel("Ngày làm (dd/MM/yyyy):")); p.add(date);
        p.add(new JLabel("Giờ bắt đầu:")); p.add(start);
        p.add(new JLabel("Giờ kết thúc:")); p.add(end);
        p.add(new JLabel("Phòng:")); p.add(room);
        p.add(new JLabel("Tên bác sĩ:")); p.add(doctor);
        p.add(new JLabel("Tên phụ tá:")); p.add(nurse);
        if (JOptionPane.showConfirmDialog(this, p, "Phân ca trực", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        if (maCa.getText().trim().isEmpty() || date.getText().trim().isEmpty() || doctor.getText().trim().isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập đầy đủ mã ca, ngày làm và tên bác sĩ!");
            return;
        }
        String rm = room.getText().trim();
        JSONObject req = new JSONObject();
        req.put("maCa", maCa.getText().trim());
        req.put("ngayLam", DateTimeUtils.toApiDate(date.getText()));
        req.put("gioBatDau", start.getText().trim());
        req.put("gioKetThuc", end.getText().trim());
        req.put("maPhong", rm.contains("-") ? rm.split("-")[0].trim() : (rm.isEmpty() ? "P101" : rm));
        req.put("tenPhong", rm.isEmpty() ? "P101" : rm);
        req.put("tenBacSi", doctor.getText().trim());
        req.put("tenYTa", nurse.getText().trim().isEmpty() ? "ĐD. Phụ trách chung" : nurse.getText().trim());
        TcpClient.sendRequest("ADMIN_SHIFT_SAVE", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(AdminShiftsPanel.this, "Đã lưu phân ca thành công!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(AdminShiftsPanel.this, message); }
        });
    }

    private void deleteSelected() {
        int r = table.getSelectedRow();
        if (r < 0 || r >= shifts.size()) { UiTheme.showError(this, "Vui lòng chọn một ca."); return; }
        ShiftAssignment s = shifts.get(r);
        if (!UiTheme.confirm(this, "Xóa ca phân công", "Xóa ca #" + s.getId() + " của " + s.getTenBacSi() + "?")) return;
        JSONObject req = new JSONObject();
        req.put("id", s.getId());
        TcpClient.sendRequest("ADMIN_SHIFT_DELETE", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(AdminShiftsPanel.this, "Đã xóa ca phân công!");
                refreshData();
            }
            @Override public void onError(String message) { UiTheme.showError(AdminShiftsPanel.this, message); }
        });
    }
}
