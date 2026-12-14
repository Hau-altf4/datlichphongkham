package com.phongkham.desktop.ui.panels.doctor;

import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.models.TimeSlot;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import com.phongkham.desktop.utils.SessionManager;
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
import java.util.ArrayList;
import java.util.List;

public class DoctorSlotTogglePanel extends JPanel implements Refreshable {
    private final SessionManager session;
    private final JTextField txtDate = UiTheme.textField(10);
    private final JLabel lblSummary = new JLabel(" ");
    private final List<TimeSlot> slots = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Khung giờ", "Đã đặt", "Tối đa", "Trạng thái"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private Doctor currentDoctor;

    public DoctorSlotTogglePanel(SessionManager session) {
        this.session = session;
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtDate.setText(DateTimeUtils.getTodayDisplay());

        JPanel controls = UiTheme.wrapBar();
        controls.add(new JLabel("Ngày (dd/MM/yyyy):"));
        controls.add(txtDate);
        JButton btnLoad = UiTheme.secondaryButton("Tải khung giờ");
        JButton btnToggle = UiTheme.primaryButton("Đóng / Mở khung đang chọn");
        JButton btnCloseAll = UiTheme.dangerButton("Đóng cả ngày");
        JButton btnOpenAll = UiTheme.successButton("Mở cả ngày");
        JButton btnAddCustom = UiTheme.warningButton("+ Thêm giờ lẻ (30p)");
        controls.add(btnLoad);
        controls.add(btnToggle);
        controls.add(btnCloseAll);
        controls.add(btnOpenAll);
        controls.add(btnAddCustom);

        JPanel top = UiTheme.pageHeader("Quản lý đóng / mở khung giờ khám", controls, lblSummary);
        add(top, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnLoad.addActionListener(e -> loadSlots());
        txtDate.addActionListener(e -> loadSlots());
        btnToggle.addActionListener(e -> toggleSelected());
        btnCloseAll.addActionListener(e -> {
            if (UiTheme.confirm(this, "Tạm đóng cả ngày", "Đóng toàn bộ ca khám ngày " + txtDate.getText().trim() + "?")) {
                sendToggle("DAY", null, false, "Đã tạm đóng nhận khám cả ngày.");
            }
        });
        btnOpenAll.addActionListener(e -> sendToggle("DAY", null, true, "Đã mở lại toàn bộ ca khám."));
        btnAddCustom.addActionListener(e -> addCustomSlot());
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                for (Doctor d : rows) {
                    if (d.getUserId() == session.getUserId()) {
                        currentDoctor = d;
                        break;
                    }
                }
                if (currentDoctor == null && !rows.isEmpty()) currentDoctor = rows.get(0);
                loadSlots();
            }

            @Override public void onError(String message) { UiTheme.showError(DoctorSlotTogglePanel.this, message); }
        });
    }

    private void loadSlots() {
        JSONObject req = new JSONObject();
        if (currentDoctor != null) req.put("doctorId", currentDoctor.getId());
        String date = DateTimeUtils.toApiDate(txtDate.getText());
        req.put("date", date);
        TcpClient.sendRequest("DOCTOR_DAY_SLOTS_LIST", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                boolean onLeave = response.optBoolean("isOnLeave", false);
                slots.clear();
                slots.addAll(ClinicSocketService.readTimeSlots(response.optJSONArray("data")));
                lblSummary.setText(onLeave
                        ? "⚠ Ngày " + date + " đang TẠM ĐÓNG NHẬN BỆNH (Nghỉ phép)."
                        : "Đang quản lý ngày " + date + " (" + slots.size() + " khung giờ)");
                model.setRowCount(0);
                for (TimeSlot s : slots) {
                    model.addRow(new Object[]{
                            s.getSlotTime(),
                            s.getBookedPatients(),
                            s.getMaxPatients(),
                            s.isRawAvailable() ? "Đang mở" : "Đã tạm đóng"
                    });
                }
            }

            @Override public void onError(String message) { UiTheme.showError(DoctorSlotTogglePanel.this, message); }
        });
    }

    private void toggleSelected() {
        int r = table.getSelectedRow();
        if (r < 0 || r >= slots.size()) {
            UiTheme.showError(this, "Vui lòng chọn một khung giờ.");
            return;
        }
        TimeSlot s = slots.get(r);
        sendToggle("SLOT", s.getSlotTime(), !s.isRawAvailable(), null);
    }

    private void addCustomSlot() {
        String slotTime = JOptionPane.showInputDialog(this, "Nhập khung giờ mới (ví dụ 17:30 - 18:00):", "17:30 - 18:00");
        if (slotTime == null || slotTime.trim().isEmpty()) return;
        sendToggle("ADD_CUSTOM", slotTime.trim(), true, "Đã thêm giờ khám lẻ: " + slotTime.trim());
    }

    private void sendToggle(String mode, String slotTime, boolean available, String msg) {
        JSONObject req = new JSONObject();
        if (currentDoctor != null) req.put("doctorId", currentDoctor.getId());
        req.put("date", DateTimeUtils.toApiDate(txtDate.getText()));
        req.put("mode", mode);
        if (slotTime != null) req.put("slotTime", slotTime);
        req.put("available", available);
        TcpClient.sendRequest("DOCTOR_SLOT_TOGGLE", req, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (msg != null) UiTheme.showInfo(DoctorSlotTogglePanel.this, msg);
                loadSlots();
            }

            @Override public void onError(String message) { UiTheme.showError(DoctorSlotTogglePanel.this, message); }
        });
    }
}
