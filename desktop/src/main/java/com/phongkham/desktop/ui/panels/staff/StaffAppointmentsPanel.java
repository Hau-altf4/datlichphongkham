package com.phongkham.desktop.ui.panels.staff;

import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.models.User;
import com.phongkham.desktop.network.ClinicSocketService;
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
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class StaffAppointmentsPanel extends JPanel implements Refreshable {
    public interface FollowUpBookingHandler {
        void onBookFollowUp(int planId, int patientId, int doctorId);
    }

    private final SessionManager session;
    private final boolean accountant;
    private final Consumer<Appointment> onReschedule;
    private final FollowUpBookingHandler onBookFollowUp;

    private final JTextField txtDate = UiTheme.textField(10);
    private final JTextField txtSearch = UiTheme.textField(18);
    private final JLabel lblCount = new JLabel("Tổng số: 0 ca");

    private final List<Appointment> fullList = new ArrayList<>();
    private final List<Appointment> displayList = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã", "STT", "Bệnh nhân", "SĐT", "Bác sĩ", "Khung giờ", "Phòng", "Trạng thái"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public StaffAppointmentsPanel(SessionManager session, Consumer<Appointment> onReschedule,
                                  FollowUpBookingHandler onBookFollowUp) {
        this.session = session;
        this.accountant = User.ROLE_ACCOUNTANT.equals(session.getRole());
        this.onReschedule = onReschedule;
        this.onBookFollowUp = onBookFollowUp;

        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        txtDate.setText(DateTimeUtils.getTodayDisplay());

        JPanel filterBar = UiTheme.wrapBar();
        filterBar.add(new JLabel("Ngày:"));
        filterBar.add(txtDate);
        filterBar.add(new JLabel("Tìm BN/SĐT/Mã:"));
        filterBar.add(txtSearch);
        JButton btnLoad = UiTheme.secondaryButton("Làm mới");
        filterBar.add(btnLoad);
        filterBar.add(lblCount);

        JPanel actionBar = UiTheme.wrapBar();
        if (accountant) {
            JButton btnInvoice = UiTheme.primaryButton("Mở hóa đơn & Thanh toán");
            btnInvoice.addActionListener(e -> openInvoice());
            actionBar.add(btnInvoice);
        } else {
            JButton btnCheckIn = UiTheme.successButton("Tiếp nhận & Cấp STT");
            JButton btnResched = UiTheme.secondaryButton("Đổi lịch");
            JButton btnCancel = UiTheme.dangerButton("Hủy lịch");
            JButton btnHandover = UiTheme.primaryButton("Bàn giao ca");
            JButton btnFollowUp = UiTheme.warningButton("Tái khám & Liên hệ");
            btnCheckIn.addActionListener(e -> checkInSelected());
            btnResched.addActionListener(e -> {
                Appointment a = selected();
                if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lịch hẹn."); return; }
                if (!Appointment.STATUS_BOOKED.equals(a.getStatus())) {
                    UiTheme.showError(this, "Chỉ đổi lịch ở trạng thái Đã đặt lịch.");
                    return;
                }
                if (onReschedule != null) onReschedule.accept(a);
            });
            btnCancel.addActionListener(e -> cancelSelected());
            btnHandover.addActionListener(e -> showHandover());
            btnFollowUp.addActionListener(e -> showFollowUps());
            actionBar.add(btnCheckIn);
            actionBar.add(btnResched);
            actionBar.add(btnCancel);
            actionBar.add(btnHandover);
            actionBar.add(btnFollowUp);
        }

        JPanel top = UiTheme.pageHeader(
                accountant ? "Kế toán · Hóa đơn & Thanh toán" : "Quản lý lịch hẹn phòng khám",
                filterBar, actionBar);

        add(top, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnLoad.addActionListener(e -> refreshData());
        txtDate.addActionListener(e -> refreshData());
        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
    }

    @Override
    public void refreshData() {
        String date = DateTimeUtils.toApiDate(txtDate.getText());
        ClinicSocketService.listAppointments(accountant ? "BILLING_QUEUE" : "GET_ALL_APPOINTMENTS", date,
                new ClinicSocketService.ListCallback() {
                    @Override
                    public void onLoaded(List<Appointment> rows) {
                        fullList.clear();
                        fullList.addAll(rows);
                        applyFilter();
                    }

                    @Override
                    public void onError(String message) {
                        UiTheme.showError(StaffAppointmentsPanel.this, message);
                    }
                });
    }

    private void applyFilter() {
        String q = txtSearch.getText().trim().toLowerCase(Locale.ROOT);
        displayList.clear();
        model.setRowCount(0);
        for (Appointment a : fullList) {
            boolean match = q.isEmpty()
                    || (a.getPatientName() != null && a.getPatientName().toLowerCase(Locale.ROOT).contains(q))
                    || (a.getPatientPhone() != null && a.getPatientPhone().toLowerCase(Locale.ROOT).contains(q))
                    || (a.getAppointmentCode() != null && a.getAppointmentCode().toLowerCase(Locale.ROOT).contains(q));
            if (!match) continue;
            displayList.add(a);
            model.addRow(new Object[]{
                    a.getAppointmentCode(),
                    a.getQueueNumber() > 0 ? ("#" + a.getQueueNumber()) : "-",
                    a.getPatientName(),
                    a.getPatientPhone(),
                    a.getDoctorName(),
                    a.getTimeSlot(),
                    a.getRoomCode(),
                    DateTimeUtils.getStatusVietnamese(a.getStatus())
            });
        }
        lblCount.setText("Tổng số: " + displayList.size() + " ca");
    }

    private Appointment selected() {
        int r = table.getSelectedRow();
        return (r >= 0 && r < displayList.size()) ? displayList.get(r) : null;
    }

    private void openInvoice() {
        Appointment a = selected();
        if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lượt khám."); return; }
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        new StaffInvoiceDialog(owner, a, this::refreshData).setVisible(true);
    }

    private void checkInSelected() {
        Appointment a = selected();
        if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lịch hẹn."); return; }
        ClinicSocketService.appointmentAction("APPOINTMENT_CHECK_IN", a.getId(), null, null,
                new TcpClient.ResponseCallback() {
                    @Override public void onSuccess(JSONObject response) {
                        int queue = response.optInt("queueNumber");
                        UiTheme.showInfo(StaffAppointmentsPanel.this, "Đã tiếp nhận bệnh nhân! Số thứ tự: #" + queue);
                        refreshData();
                    }
                    @Override public void onError(String message) {
                        UiTheme.showError(StaffAppointmentsPanel.this, message);
                    }
                });
    }

    private void cancelSelected() {
        Appointment a = selected();
        if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lịch hẹn."); return; }
        String reason = JOptionPane.showInputDialog(this, "Nhập lý do hủy lịch " + a.getAppointmentCode() + ":");
        if (reason == null) return;
        ClinicSocketService.appointmentAction("APPOINTMENT_CANCEL", a.getId(), "reason", reason.trim(),
                new TcpClient.ResponseCallback() {
                    @Override public void onSuccess(JSONObject response) {
                        UiTheme.showInfo(StaffAppointmentsPanel.this, "Đã hủy lịch.");
                        refreshData();
                    }
                    @Override public void onError(String message) {
                        UiTheme.showError(StaffAppointmentsPanel.this, message);
                    }
                });
    }

    private void showHandover() {
        TcpClient.sendRequest("HANDOVER_GET", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject handover = response.optJSONObject("data");
                if (handover == null) return;
                StringBuilder summary = new StringBuilder();
                appendHandoverGroup(summary, "Đã kết thúc:", handover.optJSONArray("completed"));
                appendHandoverGroup(summary, "Đang khám:", handover.optJSONArray("inProgress"));
                appendHandoverGroup(summary, "Sắp khám / Đang chờ:", handover.optJSONArray("waiting"));
                String status = handover.optString("status");

                if ("DRAFT".equals(status)) {
                    JTextArea area = new JTextArea(summary.toString());
                    area.setEditable(false);
                    JTextField notes = UiTheme.textField(24);
                    JPanel p = new JPanel(new BorderLayout(8, 8));
                    JScrollPane sp = new JScrollPane(area);
                    sp.setPreferredSize(new Dimension(460, 260));
                    p.add(sp, BorderLayout.CENTER);
                    JPanel np = new JPanel(new BorderLayout(6, 0));
                    np.add(new JLabel("Ghi chú bàn giao:"), BorderLayout.WEST);
                    np.add(notes, BorderLayout.CENTER);
                    p.add(np, BorderLayout.SOUTH);
                    if (JOptionPane.showConfirmDialog(StaffAppointmentsPanel.this, p,
                            "Bàn giao ca ngày " + DateTimeUtils.formatDate(handover.optString("date")),
                            JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                        submitHandover("HANDOVER_CREATE", "notes", notes.getText().trim());
                    }
                } else {
                    summary.append("\nNgười giao: ").append(handover.optString("outgoingName"))
                            .append("\nGhi chú: ").append(handover.optString("notes"));
                    if ("ACCEPTED".equals(status)) {
                        summary.append("\nNgười nhận: ").append(handover.optString("incomingName"));
                    }
                    JTextArea area = new JTextArea(summary.toString());
                    area.setEditable(false);
                    JScrollPane sp = new JScrollPane(area);
                    sp.setPreferredSize(new Dimension(460, 280));
                    if ("PENDING".equals(status) && handover.optInt("outgoingId") != session.getUserId()) {
                        int pick = JOptionPane.showOptionDialog(StaffAppointmentsPanel.this, sp,
                                "Xác nhận nhận ca ngày " + DateTimeUtils.formatDate(handover.optString("date")),
                                JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                                new String[]{"Xác nhận nhận ca", "Đóng"}, "Đóng");
                        if (pick == 0) submitHandover("HANDOVER_ACCEPT", "handoverId", handover.optInt("id"));
                    } else {
                        JOptionPane.showMessageDialog(StaffAppointmentsPanel.this, sp,
                                "Bàn giao ca ngày " + DateTimeUtils.formatDate(handover.optString("date")), JOptionPane.INFORMATION_MESSAGE);
                    }
                }
            }

            @Override public void onError(String message) { UiTheme.showError(StaffAppointmentsPanel.this, message); }
        });
    }

    private void appendHandoverGroup(StringBuilder sb, String label, JSONArray entries) {
        sb.append(label).append("\n");
        if (entries == null || entries.length() == 0) sb.append("  (Không có lịch)\n");
        for (int i = 0; entries != null && i < entries.length(); i++) {
            JSONObject e = entries.optJSONObject(i);
            sb.append("  • ").append(e.optString("code")).append(" · ").append(e.optString("time"));
            if (e.optInt("queue") > 0) sb.append(" · STT #").append(e.optInt("queue"));
            sb.append("\n");
        }
        sb.append("\n");
    }

    private void submitHandover(String action, String field, Object val) {
        JSONObject req = new JSONObject();
        req.put(field, val);
        TcpClient.sendRequest(action, req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) { showHandover(); }
            @Override public void onError(String message) { UiTheme.showError(StaffAppointmentsPanel.this, message); }
        });
    }

    private void showFollowUps() {
        TcpClient.sendRequest("FOLLOW_UP_LIST", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray plans = response.optJSONArray("data");
                if (plans == null || plans.length() == 0) {
                    UiTheme.showInfo(StaffAppointmentsPanel.this, "Chưa có kế hoạch tái khám.");
                    return;
                }
                String[] labels = new String[plans.length()];
                for (int i = 0; i < labels.length; i++) {
                    JSONObject plan = plans.optJSONObject(i);
                    labels[i] = plan.optString("patientName") + " · " + plan.optString("dueDate")
                            + ("BOOKED".equals(plan.optString("status")) ? " · Đã đặt" : "");
                }
                JComboBox<String> cbo = UiTheme.comboBox(labels);
                if (JOptionPane.showConfirmDialog(StaffAppointmentsPanel.this, cbo, "Kế hoạch tái khám",
                        JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                JSONObject plan = plans.optJSONObject(cbo.getSelectedIndex());
                JTextField note = UiTheme.textField(24);
                note.setText(plan.optString("contactNote"));
                JPanel p = new JPanel(new GridLayout(3, 1, 6, 6));
                p.add(new JLabel("Bệnh nhân: " + plan.optString("patientName") + " · SĐT: " + plan.optString("patientPhone")));
                p.add(new JLabel("Ngày tái khám: " + plan.optString("dueDate")));
                p.add(note);
                String[] opts = "BOOKED".equals(plan.optString("status"))
                        ? new String[]{"Lưu ghi chú liên hệ", "Đóng"}
                        : new String[]{"Lưu ghi chú liên hệ", "Đặt lịch tái khám", "Đóng"};
                int pick = JOptionPane.showOptionDialog(StaffAppointmentsPanel.this, p, "Liên hệ tái khám",
                        JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opts, "Đóng");
                if (pick == 0) {
                    JSONObject req = new JSONObject();
                    req.put("planId", plan.optInt("id"));
                    req.put("note", note.getText().trim());
                    TcpClient.sendRequest("FOLLOW_UP_CONTACT", req, new TcpClient.ResponseCallback() {
                        @Override public void onSuccess(JSONObject r) { showFollowUps(); }
                        @Override public void onError(String m) { UiTheme.showError(StaffAppointmentsPanel.this, m); }
                    });
                } else if (pick == 1 && !"BOOKED".equals(plan.optString("status")) && onBookFollowUp != null) {
                    onBookFollowUp.onBookFollowUp(plan.optInt("id"), plan.optInt("patientId"), plan.optInt("doctorId"));
                }
            }

            @Override public void onError(String message) { UiTheme.showError(StaffAppointmentsPanel.this, message); }
        });
    }
}
