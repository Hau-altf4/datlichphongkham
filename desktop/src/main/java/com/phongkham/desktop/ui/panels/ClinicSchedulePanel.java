package com.phongkham.desktop.ui.panels;

import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import com.phongkham.desktop.utils.SessionManager;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

public class ClinicSchedulePanel extends JPanel implements Refreshable {
    private final SessionManager session;
    private final String role;
    private final JTextField txtDate = UiTheme.textField(10);
    private final List<JSONObject> doctors = new ArrayList<>();
    private final List<JSONObject> shiftRows = new ArrayList<>();
    private final List<JSONObject> supportRows = new ArrayList<>();

    private final DefaultTableModel shiftModel = new DefaultTableModel(
            new String[]{"ID", "Ca", "Phòng", "Bác sĩ", "Loại", "Trạng thái"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable tblShifts = new JTable(shiftModel);

    private final DefaultTableModel extraModel = new DefaultTableModel(
            new String[]{"Loại", "ID", "Họ tên / Bác sĩ", "Ca", "Chi tiết"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable tblExtra = new JTable(extraModel);

    public ClinicSchedulePanel(SessionManager session) {
        this.session = session;
        this.role = session.getRole();
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtDate.setText(DateTimeUtils.getTodayDisplay());

        JPanel controls = UiTheme.wrapBar();
        controls.add(new JLabel("Ngày (dd/MM/yyyy):"));
        controls.add(txtDate);
        JButton btnLoad = UiTheme.primaryButton("Xem lịch");
        controls.add(btnLoad);

        if ("DOCTOR".equals(role) || "NURSE".equals(role) || "STAFF".equals(role)) {
            JButton btnAvail = UiTheme.secondaryButton("Khai báo rảnh / bận");
            btnAvail.addActionListener(e -> declareAvailability());
            controls.add(btnAvail);
        }
        if ("STAFF".equals(role) || "HR_MANAGER".equals(role)) {
            JButton btnAssign = UiTheme.successButton("Công bố ca mới");
            btnAssign.addActionListener(e -> assignShift());
            controls.add(btnAssign);

            JButton btnSupport = UiTheme.secondaryButton("Thêm nhân sự hỗ trợ");
            btnSupport.addActionListener(e -> addSupportToSelected());
            controls.add(btnSupport);
        }
        if ("OPS_MANAGER".equals(role)) {
            JButton btnReplaceDoc = UiTheme.warningButton("Thay bác sĩ");
            btnReplaceDoc.addActionListener(e -> replaceSelectedDoctor());
            controls.add(btnReplaceDoc);

            JButton btnReplaceSup = UiTheme.secondaryButton("Thay người hỗ trợ");
            btnReplaceSup.addActionListener(e -> replaceSelectedSupport());
            controls.add(btnReplaceSup);

            JButton btnLock = UiTheme.dangerButton("Khóa ca đã qua");
            btnLock.addActionListener(e -> lockSelectedShift());
            controls.add(btnLock);
        }

        JPanel top = UiTheme.pageHeader("Lịch ca phòng khám", controls);
        add(top, BorderLayout.NORTH);

        JPanel shiftBox = UiTheme.cardPanel();
        shiftBox.setLayout(new BorderLayout(6, 6));
        shiftBox.add(UiTheme.subTitle("Danh sách ca trực / ca khám đã công bố"), BorderLayout.NORTH);
        shiftBox.add(UiTheme.scrollTable(tblShifts), BorderLayout.CENTER);

        JPanel extraBox = UiTheme.cardPanel();
        extraBox.setLayout(new BorderLayout(6, 6));
        extraBox.add(UiTheme.subTitle("Khai báo rảnh/bận & Nhân sự hỗ trợ ca"), BorderLayout.NORTH);
        extraBox.add(UiTheme.scrollTable(tblExtra), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, shiftBox, extraBox);
        split.setResizeWeight(0.55);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        btnLoad.addActionListener(e -> loadSchedule());
        txtDate.addActionListener(e -> loadSchedule());
    }

    @Override
    public void refreshData() {
        TcpClient.sendRequest("GET_DOCTORS", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                doctors.clear();
                JSONArray data = response.optJSONArray("data");
                for (int i = 0; data != null && i < data.length(); i++) {
                    JSONObject row = data.optJSONObject(i);
                    if (row != null) doctors.add(row);
                }
                loadSchedule();
            }

            @Override
            public void onError(String message) {
                loadSchedule();
            }
        });
    }

    private void loadSchedule() {
        String date = DateTimeUtils.toApiDate(txtDate.getText());
        shiftRows.clear();
        supportRows.clear();
        shiftModel.setRowCount(0);
        extraModel.setRowCount(0);

        if ("NURSE".equals(role)) {
            loadSupportOnly(date);
            return;
        }
        JSONObject req = new JSONObject();
        req.put("date", date);
        TcpClient.sendRequest("SCHEDULE_LIST", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject payload = response.optJSONObject("data");
                if (payload == null) return;
                JSONArray assignments = payload.optJSONArray("assignments");
                for (int i = 0; assignments != null && i < assignments.length(); i++) {
                    JSONObject shift = assignments.optJSONObject(i);
                    if (shift == null) continue;
                    shiftRows.add(shift);
                    shiftModel.addRow(new Object[]{
                            shift.optInt("id"),
                            shiftLabel(shift.optString("shift")),
                            shift.optString("room"),
                            doctorName(shift.optInt("doctorId")),
                            "CLINIC".equals(shift.optString("type")) ? "Ca khám" : "Ca trực",
                            shift.optBoolean("locked") ? "Đã khóa" : "Đang mở"
                    });
                }
                JSONArray availability = payload.optJSONArray("availability");
                for (int i = 0; availability != null && i < availability.length(); i++) {
                    JSONObject entry = availability.optJSONObject(i);
                    if (entry == null) continue;
                    extraModel.addRow(new Object[]{
                            "Khai báo BS",
                            entry.optInt("doctorId"),
                            doctorName(entry.optInt("doctorId")),
                            shiftLabel(entry.optString("shift")),
                            entry.optBoolean("available") ? "Rảnh" : ("Bận: " + entry.optString("reason"))
                    });
                }
                if (!"DOCTOR".equals(role)) {
                    loadSupportOnly(date);
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(ClinicSchedulePanel.this, message);
            }
        });
    }

    private void loadSupportOnly(String date) {
        JSONObject req = new JSONObject();
        req.put("date", date);
        TcpClient.sendRequest("SHIFT_SUPPORT_LIST", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray support = response.optJSONArray("data");
                for (int i = 0; support != null && i < support.length(); i++) {
                    JSONObject row = support.optJSONObject(i);
                    if (row == null) continue;
                    supportRows.add(row);
                    String type = "NURSE".equals(row.optString("role")) ? "Phụ tá" : "Lễ tân";
                    extraModel.addRow(new Object[]{
                            "Hỗ trợ (" + type + ")",
                            row.optInt("id"),
                            row.optString("name"),
                            shiftLabel(row.optString("shift")),
                            "Ca #" + row.optInt("assignmentId")
                    });
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(ClinicSchedulePanel.this, message);
            }
        });
    }

    private void declareAvailability() {
        String date = DateTimeUtils.toApiDate(txtDate.getText());
        JComboBox<String> cboShift = UiTheme.comboBox(new String[]{"Ca sáng · 07:00–14:00", "Ca chiều · 14:00–21:00"});
        JComboBox<String> cboStatus = UiTheme.comboBox(new String[]{"Rảnh", "Bận"});
        JTextField txtReason = UiTheme.textField(18);
        JPanel form = new JPanel(new GridLayout(3, 2, 8, 8));
        form.add(new JLabel("Ca:")); form.add(cboShift);
        form.add(new JLabel("Trạng thái:")); form.add(cboStatus);
        form.add(new JLabel("Lý do nếu bận:")); form.add(txtReason);

        if (JOptionPane.showConfirmDialog(this, form, "Khai báo rảnh/bận ngày " + date,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;

        JSONObject req = new JSONObject();
        req.put("date", date);
        req.put("shift", cboShift.getSelectedIndex() == 0 ? "AM" : "PM");
        req.put("available", cboStatus.getSelectedIndex() == 0);
        req.put("reason", txtReason.getText().trim());
        TcpClient.sendRequest("DOCTOR".equals(role) ? "AVAILABILITY_SET" : "SUPPORT_AVAILABILITY_SET", req,
                new TcpClient.ResponseCallback() {
                    @Override public void onSuccess(JSONObject response) { loadSchedule(); }
                    @Override public void onError(String message) { UiTheme.showError(ClinicSchedulePanel.this, message); }
                });
    }

    private void assignShift() {
        if (doctors.isEmpty()) {
            UiTheme.showError(this, "Chưa tải được danh sách bác sĩ.");
            return;
        }
        String date = DateTimeUtils.toApiDate(txtDate.getText());
        String[] docNames = doctors.stream().map(d -> d.optString("fullName")).toArray(String[]::new);
        JComboBox<String> cboDoc = UiTheme.comboBox(docNames);
        JComboBox<String> cboShift = UiTheme.comboBox(new String[]{"Ca sáng · 07:00–14:00", "Ca chiều · 14:00–21:00"});
        JComboBox<String> cboType = UiTheme.comboBox(new String[]{"Ca khám", "Ca trực"});
        JComboBox<String> cboRoom = UiTheme.comboBox(new String[]{"P101", "P102", "P103", "P104", "P105"});
        JTextField txtCap = UiTheme.textField(6);
        txtCap.setText("3");

        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        form.add(new JLabel("Bác sĩ:")); form.add(cboDoc);
        form.add(new JLabel("Ca:")); form.add(cboShift);
        form.add(new JLabel("Loại ca:")); form.add(cboType);
        form.add(new JLabel("Phòng:")); form.add(cboRoom);
        form.add(new JLabel("Số BN tối đa/khung:")); form.add(txtCap);

        if (JOptionPane.showConfirmDialog(this, form, "Công bố ca ngày " + date,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;

        JSONObject req = new JSONObject();
        req.put("doctorId", doctors.get(cboDoc.getSelectedIndex()).optInt("id"));
        req.put("date", date);
        req.put("shift", cboShift.getSelectedIndex() == 0 ? "AM" : "PM");
        req.put("room", cboRoom.getSelectedItem());
        req.put("type", cboType.getSelectedIndex() == 0 ? "CLINIC" : "ON_CALL");
        req.put("capacity", txtCap.getText().trim());
        TcpClient.sendRequest("SHIFT_ASSIGN", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) { loadSchedule(); }
            @Override public void onError(String message) { UiTheme.showError(ClinicSchedulePanel.this, message); }
        });
    }

    private void addSupportToSelected() {
        int row = tblShifts.getSelectedRow();
        if (row < 0 || row >= shiftRows.size()) {
            UiTheme.showError(this, "Vui lòng chọn một ca trong bảng trên để thêm nhân sự hỗ trợ.");
            return;
        }
        int shiftId = shiftRows.get(row).optInt("id");
        String[] choices = {"Phụ tá", "Lễ tân"};
        int pick = JOptionPane.showOptionDialog(this, "Chọn vai trò hỗ trợ:", "Thêm nhân sự hỗ trợ",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, choices, choices[0]);
        if (pick < 0) return;
        chooseSupportCandidate(shiftId, pick == 0 ? "NURSE" : "STAFF", 0);
    }

    private void replaceSelectedSupport() {
        int row = tblExtra.getSelectedRow();
        if (row < 0) {
            UiTheme.showError(this, "Vui lòng chọn một dòng nhân sự hỗ trợ ở bảng dưới.");
            return;
        }
        String kind = String.valueOf(extraModel.getValueAt(row, 0));
        if (!kind.startsWith("Hỗ trợ")) {
            UiTheme.showError(this, "Dòng đang chọn không phải nhân sự hỗ trợ.");
            return;
        }
        int supportId = Integer.parseInt(String.valueOf(extraModel.getValueAt(row, 1)));
        for (JSONObject s : supportRows) {
            if (s.optInt("id") == supportId) {
                chooseSupportCandidate(s.optInt("assignmentId"), s.optString("role"), supportId);
                return;
            }
        }
    }

    private void chooseSupportCandidate(int assignmentId, String supportRole, int replacementId) {
        JSONObject req = new JSONObject();
        req.put("assignmentId", assignmentId);
        req.put("role", supportRole);
        TcpClient.sendRequest("SHIFT_SUPPORT_CANDIDATES", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray candidates = response.optJSONArray("data");
                if (candidates == null || candidates.length() == 0) {
                    UiTheme.showInfo(ClinicSchedulePanel.this, "Chưa có nhân sự cùng vai trò còn rảnh.");
                    return;
                }
                String[] names = new String[candidates.length()];
                for (int i = 0; i < names.length; i++) {
                    names[i] = candidates.optJSONObject(i).optString("name");
                }
                JComboBox<String> cbo = UiTheme.comboBox(names);
                JTextField txtReason = UiTheme.textField(18);
                JPanel p = new JPanel(new GridLayout(replacementId == 0 ? 1 : 2, 2, 8, 8));
                p.add(new JLabel("Nhân sự:")); p.add(cbo);
                if (replacementId != 0) {
                    p.add(new JLabel("Lý do thay ca:")); p.add(txtReason);
                }
                if (JOptionPane.showConfirmDialog(ClinicSchedulePanel.this, p, "Chọn nhân sự hỗ trợ",
                        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
                int empId = candidates.optJSONObject(cbo.getSelectedIndex()).optInt("id");
                if (replacementId == 0) {
                    JSONObject body = new JSONObject();
                    body.put("assignmentId", assignmentId);
                    body.put("role", supportRole);
                    body.put("employeeId", empId);
                    TcpClient.sendRequest("SHIFT_SUPPORT_ASSIGN", body, new TcpClient.ResponseCallback() {
                        @Override public void onSuccess(JSONObject r) { loadSchedule(); }
                        @Override public void onError(String m) { UiTheme.showError(ClinicSchedulePanel.this, m); }
                    });
                } else {
                    JSONObject body = new JSONObject();
                    body.put("supportId", replacementId);
                    body.put("employeeId", empId);
                    body.put("reason", txtReason.getText().trim());
                    TcpClient.sendRequest("SHIFT_SUPPORT_REPLACE", body, new TcpClient.ResponseCallback() {
                        @Override public void onSuccess(JSONObject r) { loadSchedule(); }
                        @Override public void onError(String m) { UiTheme.showError(ClinicSchedulePanel.this, m); }
                    });
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(ClinicSchedulePanel.this, message);
            }
        });
    }

    private void replaceSelectedDoctor() {
        int row = tblShifts.getSelectedRow();
        if (row < 0 || row >= shiftRows.size()) {
            UiTheme.showError(this, "Vui lòng chọn một ca trong bảng trên.");
            return;
        }
        int shiftId = shiftRows.get(row).optInt("id");
        JSONObject req = new JSONObject();
        req.put("assignmentId", shiftId);
        TcpClient.sendRequest("SHIFT_REPLACEMENT_CANDIDATES", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray candidates = response.optJSONArray("data");
                if (candidates == null || candidates.length() == 0) {
                    UiTheme.showInfo(ClinicSchedulePanel.this, "Chưa có bác sĩ cùng chuyên khoa còn rảnh cho ca đã báo bận.");
                    return;
                }
                String[] names = new String[candidates.length()];
                for (int i = 0; i < names.length; i++) names[i] = candidates.optJSONObject(i).optString("name");
                JComboBox<String> cbo = UiTheme.comboBox(names);
                JTextField txtReason = UiTheme.textField(18);
                JPanel p = new JPanel(new GridLayout(2, 2, 8, 8));
                p.add(new JLabel("Bác sĩ thay thế:")); p.add(cbo);
                p.add(new JLabel("Lý do thay thế:")); p.add(txtReason);
                if (JOptionPane.showConfirmDialog(ClinicSchedulePanel.this, p, "Xác nhận thay bác sĩ",
                        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
                JSONObject body = new JSONObject();
                body.put("assignmentId", shiftId);
                body.put("doctorId", candidates.optJSONObject(cbo.getSelectedIndex()).optInt("id"));
                body.put("reason", txtReason.getText().trim());
                TcpClient.sendRequest("SHIFT_REPLACE", body, new TcpClient.ResponseCallback() {
                    @Override public void onSuccess(JSONObject r) { loadSchedule(); }
                    @Override public void onError(String m) { UiTheme.showError(ClinicSchedulePanel.this, m); }
                });
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(ClinicSchedulePanel.this, message);
            }
        });
    }

    private void lockSelectedShift() {
        int row = tblShifts.getSelectedRow();
        if (row < 0 || row >= shiftRows.size()) {
            UiTheme.showError(this, "Vui lòng chọn một ca đã qua để khóa.");
            return;
        }
        int shiftId = shiftRows.get(row).optInt("id");
        if (!UiTheme.confirm(this, "Khóa ca", "Xác nhận ca #" + shiftId + " đã hoàn thành và khóa ca?")) return;
        JSONObject req = new JSONObject();
        req.put("id", shiftId);
        TcpClient.sendRequest("SHIFT_LOCK", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) { loadSchedule(); }
            @Override public void onError(String message) { UiTheme.showError(ClinicSchedulePanel.this, message); }
        });
    }

    private String doctorName(int id) {
        for (JSONObject doctor : doctors) {
            if (doctor.optInt("id") == id) return doctor.optString("fullName");
        }
        return "Bác sĩ #" + id;
    }

    private static String shiftLabel(String code) {
        return "AM".equals(code) ? "Sáng (07:00–14:00)" : "Chiều (14:00–21:00)";
    }
}
