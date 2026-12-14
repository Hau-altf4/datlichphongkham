package com.phongkham.desktop.ui.panels.owner;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

public class OwnerStaffSchedulePanel extends JPanel implements Refreshable {
    private final JTextField txtDate = UiTheme.textField(10);
    private final JComboBox<String> cboFilter = UiTheme.comboBox(new String[]{"Tất cả", "Bác sĩ", "Nhân viên / ĐD", "Nghỉ phép"});
    private final JLabel lblDoctorOnDuty = new JLabel("0 bác sĩ");
    private final JLabel lblStaffOnDuty = new JLabel("0 nhân sự");
    private final JLabel lblOnLeave = new JLabel("0 người");

    private final List<JSONObject> allItems = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Vai trò", "Họ tên", "Ca trực", "Phòng", "SĐT", "Trạng thái", "Ghi chú"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public OwnerStaffSchedulePanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtDate.setText(DateTimeUtils.getTodayDisplay());

        JPanel top = new JPanel(new BorderLayout(8, 8));
        top.setOpaque(false);
        top.add(UiTheme.sectionTitle("Lịch trực & Nghỉ phép nhân sự"), BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(1, 3, 10, 10));
        cards.setOpaque(false);
        cards.add(UiTheme.metricCard("Bác sĩ đang trực", lblDoctorOnDuty, UiTheme.PRIMARY));
        cards.add(UiTheme.metricCard("Nhân sự đang trực", lblStaffOnDuty, UiTheme.SUCCESS));
        cards.add(UiTheme.metricCard("Nghỉ phép", lblOnLeave, UiTheme.DANGER));
        top.add(cards, BorderLayout.CENTER);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        controls.setOpaque(false);
        controls.add(new JLabel("Ngày (dd/MM/yyyy):"));
        controls.add(txtDate);
        controls.add(new JLabel("Lọc:"));
        controls.add(cboFilter);
        JButton btnLoad = UiTheme.primaryButton("Xem lịch");
        controls.add(btnLoad);
        top.add(controls, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnLoad.addActionListener(e -> refreshData());
        txtDate.addActionListener(e -> refreshData());
        cboFilter.addActionListener(e -> applyFilter());
    }

    @Override
    public void refreshData() {
        JSONObject req = new JSONObject();
        req.put("date", DateTimeUtils.toApiDate(txtDate.getText()));
        TcpClient.sendRequest("OWNER_STAFF_SCHEDULE", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                allItems.clear();
                JSONArray rows = response.optJSONArray("data");
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject r = rows.optJSONObject(i);
                    if (r != null) allItems.add(r);
                }
                lblDoctorOnDuty.setText(response.optInt("doctorOnDuty", 0) + " bác sĩ");
                lblStaffOnDuty.setText(response.optInt("staffOnDuty", 0) + " nhân sự");
                lblOnLeave.setText(response.optInt("onLeaveCount", 0) + " người");
                applyFilter();
            }

            @Override public void onError(String message) { UiTheme.showError(OwnerStaffSchedulePanel.this, message); }
        });
    }

    private void applyFilter() {
        int idx = cboFilter.getSelectedIndex();
        model.setRowCount(0);
        for (JSONObject r : allItems) {
            String role = r.optString("role");
            boolean onLeave = r.optBoolean("isOnLeave");
            if (idx == 1 && !"BÁC SĨ".equals(role)) continue;
            if (idx == 2 && "BÁC SĨ".equals(role)) continue;
            if (idx == 3 && !onLeave) continue;
            model.addRow(new Object[]{
                    role, r.optString("name"), r.optString("shiftTime"), r.optString("room"),
                    r.optString("phone"), onLeave ? "Nghỉ phép" : "Đang trực", r.optString("note")
            });
        }
    }
}
