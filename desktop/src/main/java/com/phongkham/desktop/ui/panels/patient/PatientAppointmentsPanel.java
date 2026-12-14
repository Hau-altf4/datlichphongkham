package com.phongkham.desktop.ui.panels.patient;

import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.models.PrescriptionItem;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import org.json.JSONObject;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class PatientAppointmentsPanel extends JPanel implements Refreshable {
    private final Consumer<Appointment> onReschedule;
    private final List<Appointment> appointments = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Mã lịch", "Bác sĩ", "Chuyên khoa", "Ngày", "Khung giờ", "STT", "Trạng thái", "Triệu chứng"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public PatientAppointmentsPanel(Consumer<Appointment> onReschedule) {
        this.onReschedule = onReschedule;
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel actions = UiTheme.wrapBar();
        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JButton btnDetail = UiTheme.primaryButton("Xem chi tiết / Chuyển viện");
        JButton btnRecord = UiTheme.successButton("Hồ sơ & Đơn thuốc");
        JButton btnReview = UiTheme.warningButton("Đánh giá BS");
        JButton btnResched = UiTheme.secondaryButton("Đổi lịch");
        JButton btnCancel = UiTheme.dangerButton("Hủy lịch");
        actions.add(btnRefresh);
        actions.add(btnDetail);
        actions.add(btnRecord);
        actions.add(btnReview);
        actions.add(btnResched);
        actions.add(btnCancel);
        JPanel top = UiTheme.pageHeader("Lịch hẹn khám của tôi", actions);

        add(top, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshData());
        btnDetail.addActionListener(e -> showDetail());
        btnRecord.addActionListener(e -> showMedicalRecord());
        btnReview.addActionListener(e -> reviewDoctor());
        btnResched.addActionListener(e -> {
            Appointment a = selected();
            if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lịch hẹn."); return; }
            if (!Appointment.STATUS_BOOKED.equals(a.getStatus())) {
                UiTheme.showError(this, "Chỉ có thể đổi lịch đang ở trạng thái Đã đặt lịch.");
                return;
            }
            onReschedule.accept(a);
        });
        btnCancel.addActionListener(e -> cancelAppointment());
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listAppointments("APPOINTMENT_LIST_OWN", null, new ClinicSocketService.ListCallback() {
            @Override
            public void onLoaded(List<Appointment> rows) {
                appointments.clear();
                appointments.addAll(rows);
                model.setRowCount(0);
                for (Appointment a : appointments) {
                    model.addRow(new Object[]{
                            a.getAppointmentCode(),
                            a.getDoctorName(),
                            a.getSpecialtyName(),
                            DateTimeUtils.formatDate(a.getAppointmentDate()),
                            a.getTimeSlot(),
                            a.getQueueNumber() > 0 ? ("#" + a.getQueueNumber()) : "-",
                            DateTimeUtils.getStatusVietnamese(a.getStatus()),
                            a.getSymptoms()
                    });
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(PatientAppointmentsPanel.this, message);
            }
        });
    }

    private Appointment selected() {
        int r = table.getSelectedRow();
        return (r >= 0 && r < appointments.size()) ? appointments.get(r) : null;
    }

    private void showDetail() {
        Appointment a = selected();
        if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lịch hẹn."); return; }
        if (Appointment.STATUS_REFERRED.equals(a.getStatus())) {
            showReferral(a);
            return;
        }
        UiTheme.showInfo(this, "Mã lịch hẹn: " + a.getAppointmentCode()
                + "\nBác sĩ: " + a.getDoctorName() + " (" + a.getSpecialtyName() + ")"
                + "\nNgày khám: " + DateTimeUtils.formatDate(a.getAppointmentDate()) + " · " + a.getTimeSlot()
                + "\nPhòng: " + a.getRoomCode()
                + "\nTrạng thái: " + DateTimeUtils.getStatusVietnamese(a.getStatus())
                + "\nSố thứ tự: " + (a.getQueueNumber() > 0 ? "#" + a.getQueueNumber() : "Chưa cấp")
                + "\nTriệu chứng: " + a.getSymptoms()
                + "\nThời gian đặt: " + a.getCreatedAt());
    }

    private void showReferral(Appointment a) {
        ClinicSocketService.appointmentAction("REFERRAL_GET", a.getId(), null, null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONObject r = response.optJSONObject("data");
                if (r == null) return;
                String text = "Phòng khám Lê Lợi\nMã lần khám: " + r.optString("appointmentCode")
                        + "\nBệnh nhân: " + r.optString("patientName")
                        + "\nNơi tiếp nhận: " + r.optString("destination")
                        + "\nMức độ: " + r.optString("urgency")
                        + "\nLý do: " + r.optString("reason")
                        + "\nThời điểm: " + r.optString("createdAt");
                int pick = JOptionPane.showOptionDialog(PatientAppointmentsPanel.this, text, "Phiếu chuyển viện",
                        JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                        new String[]{"Lưu phiếu (.txt)", "Đóng"}, "Đóng");
                if (pick == 0) {
                    JFileChooser fc = new JFileChooser();
                    fc.setSelectedFile(new File("phieu-chuyen-vien-" + r.optString("appointmentCode") + ".txt"));
                    if (fc.showSaveDialog(PatientAppointmentsPanel.this) == JFileChooser.APPROVE_OPTION) {
                        try {
                            Files.write(fc.getSelectedFile().toPath(), text.getBytes(StandardCharsets.UTF_8));
                            UiTheme.showInfo(PatientAppointmentsPanel.this, "Đã lưu phiếu chuyển viện.");
                        } catch (Exception ex) {
                            UiTheme.showError(PatientAppointmentsPanel.this, ex.getMessage());
                        }
                    }
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(PatientAppointmentsPanel.this, message);
            }
        });
    }

    private void cancelAppointment() {
        Appointment a = selected();
        if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lịch hẹn."); return; }
        String reason = JOptionPane.showInputDialog(this, "Nhập lý do hủy lịch " + a.getAppointmentCode() + ":",
                "Hủy lịch hẹn", JOptionPane.PLAIN_MESSAGE);
        if (reason == null) return;
        if (reason.trim().isEmpty()) {
            UiTheme.showError(this, "Vui lòng nhập lý do hủy.");
            return;
        }
        ClinicSocketService.appointmentAction("APPOINTMENT_CANCEL", a.getId(), "reason", reason.trim(),
                new TcpClient.ResponseCallback() {
                    @Override public void onSuccess(JSONObject response) {
                        UiTheme.showInfo(PatientAppointmentsPanel.this, "Đã hủy lịch thành công.");
                        refreshData();
                    }
                    @Override public void onError(String message) {
                        UiTheme.showError(PatientAppointmentsPanel.this, message);
                    }
                });
    }

    private void showMedicalRecord() {
        Appointment a = selected();
        if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lịch hẹn."); return; }
        ClinicSocketService.appointmentAction("GET_MEDICAL_RECORD", a.getId(), null, null,
                new TcpClient.ResponseCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        JSONObject rec = response.optJSONObject("data");
                        if (rec == null) return;
                        StringBuilder sb = new StringBuilder();
                        sb.append("Mã khám: ").append(a.getAppointmentCode())
                                .append("\nBác sĩ: ").append(a.getDoctorName())
                                .append("\nNgày khám: ").append(DateTimeUtils.formatDate(a.getAppointmentDate())).append(" · ").append(a.getTimeSlot())
                                .append("\n\nTriệu chứng: ").append(rec.optString("symptoms"))
                                .append("\nChẩn đoán: ").append(rec.optString("diagnosis"))
                                .append("\nChỉ định: ").append(rec.optString("tests"))
                                .append("\nLời dặn: ").append(rec.optString("notes"))
                                .append("\nTái khám: ").append(DateTimeUtils.formatDate(rec.optString("followUpDate")))
                                .append("\n\n--- ĐƠN THUỐC ---\n");
                        List<PrescriptionItem> rx = ClinicSocketService.readPrescription(rec.optJSONArray("prescription"));
                        if (rx.isEmpty()) sb.append("(Không có thuốc)\n");
                        for (PrescriptionItem item : rx) {
                            sb.append("- ").append(item.getMedicineName()).append(" (")
                                    .append(item.getQuantity()).append(" ").append(item.getUnit()).append("): ")
                                    .append(item.getDosage()).append(" · ").append(item.getInstructions()).append("\n");
                        }
                        JTextArea area = new JTextArea(sb.toString());
                        area.setEditable(false);
                        area.setFont(UiTheme.FONT_BODY);
                        JScrollPane sp = new JScrollPane(area);
                        sp.setPreferredSize(new Dimension(540, 360));
                        int pick = JOptionPane.showOptionDialog(PatientAppointmentsPanel.this, sp,
                                "Hồ sơ khám & Đơn thuốc", JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE,
                                null, new String[]{"Tải phiếu khám (.TXT) qua TCP", "Đóng"}, "Đóng");
                        if (pick == 0) downloadRecordFile(a);
                    }

                    @Override
                    public void onError(String message) {
                        UiTheme.showError(PatientAppointmentsPanel.this, message);
                    }
                });
    }

    private void downloadRecordFile(Appointment a) {
        JSONObject req = new JSONObject();
        req.put("appointmentId", a.getId());
        File exportDir = new File("desktop/tcp_downloads");
        TcpClient.downloadFile("DOWNLOAD_RECORD_FILE", req, exportDir, new TcpClient.FileCallback() {
            @Override
            public void onSuccess(File file) {
                try {
                    String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                    JTextArea area = new JTextArea("Đã nhận qua TCP Socket: " + file.getAbsolutePath()
                            + "\nDung lượng: " + file.length() + " bytes\n\n" + content);
                    area.setEditable(false);
                    JScrollPane sp = new JScrollPane(area);
                    sp.setPreferredSize(new Dimension(540, 360));
                    JOptionPane.showMessageDialog(PatientAppointmentsPanel.this, sp, "File TCP từ Server", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    UiTheme.showInfo(PatientAppointmentsPanel.this, "Đã lưu tại: " + file.getAbsolutePath());
                }
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(PatientAppointmentsPanel.this, message);
            }
        });
    }

    private void reviewDoctor() {
        Appointment a = selected();
        if (a == null) { UiTheme.showError(this, "Vui lòng chọn một lịch hẹn."); return; }
        JSONObject req = new JSONObject();
        req.put("appointmentId", a.getId());
        TcpClient.sendRequest("REVIEW_GET", req, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                JSONObject existing = response.optJSONObject("data");
                openReviewDialog(a, existing);
            }
            @Override public void onError(String message) {
                openReviewDialog(a, null);
            }
        });
    }

    private void openReviewDialog(Appointment a, JSONObject existing) {
        JComboBox<Integer> cboRating = new JComboBox<>(new Integer[]{5, 4, 3, 2, 1});
        JTextField txtComment = UiTheme.textField(24);
        if (existing != null) {
            int r = (int) Math.round(existing.optDouble("rating", 5));
            cboRating.setSelectedItem(Math.max(1, Math.min(5, r)));
            txtComment.setText(existing.optString("comment"));
        }
        JPanel p = new JPanel(new GridLayout(2, 2, 8, 8));
        p.add(new JLabel("Số sao (1–5):")); p.add(cboRating);
        p.add(new JLabel("Nhận xét:")); p.add(txtComment);
        if (JOptionPane.showConfirmDialog(this, p, "Đánh giá BS " + a.getDoctorName(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;

        JSONObject body = new JSONObject();
        body.put("appointmentId", a.getId());
        body.put("rating", (Integer) cboRating.getSelectedItem());
        body.put("comment", txtComment.getText().trim());
        TcpClient.sendRequest("REVIEW_SAVE", body, new TcpClient.ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {
                UiTheme.showInfo(PatientAppointmentsPanel.this, "Đã gửi đánh giá bác sĩ thành công!");
            }
            @Override public void onError(String message) {
                UiTheme.showError(PatientAppointmentsPanel.this, message);
            }
        });
    }
}
