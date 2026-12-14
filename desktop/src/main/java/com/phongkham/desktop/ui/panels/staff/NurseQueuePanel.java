package com.phongkham.desktop.ui.panels.staff;

import com.phongkham.desktop.models.Appointment;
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
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

public class NurseQueuePanel extends JPanel implements Refreshable {
    private final JLabel lblCalling = new JLabel("Chưa gọi bệnh nhân nào");
    private final List<Appointment> allList = new ArrayList<>();
    private final List<Appointment> displayList = new ArrayList<>();
    private Appointment currentCalling;

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"STT", "Mã", "Bệnh nhân", "SĐT", "Loại lịch", "Bác sĩ", "Phòng", "Khung giờ", "Trạng thái"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    public NurseQueuePanel() {
        setLayout(new BorderLayout(10, 10));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel top = new JPanel(new BorderLayout(8, 8));
        top.setOpaque(false);
        top.add(UiTheme.sectionTitle("Phụ tá · Tiếp nhận, gọi và chuyển bệnh nhân"), BorderLayout.NORTH);

        JPanel callingCard = UiTheme.cardPanel();
        callingCard.setLayout(new BorderLayout(10, 6));
        lblCalling.setFont(new Font("SansSerif", Font.BOLD, 15));
        lblCalling.setForeground(UiTheme.PRIMARY_DARK);
        callingCard.add(lblCalling, BorderLayout.CENTER);

        JPanel callBtns = UiTheme.wrapBar();
        JButton btnNext = UiTheme.primaryButton("Gọi bệnh nhân tiếp theo");
        JButton btnRecall = UiTheme.secondaryButton("Gọi lại");
        JButton btnCheckIn = UiTheme.secondaryButton("Tiếp nhận bệnh nhân");
        callBtns.add(btnNext);
        callBtns.add(btnRecall);
        callBtns.add(btnCheckIn);
        callingCard.add(callBtns, BorderLayout.EAST);
        top.add(callingCard, BorderLayout.CENTER);

        JButton btnRefresh = UiTheme.secondaryButton("Làm mới");
        JPanel searchRow = UiTheme.wrapBar();
        searchRow.add(btnRefresh);
        top.add(searchRow, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(UiTheme.scrollTable(table), BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshData());
        btnNext.addActionListener(e -> callNext());
        btnRecall.addActionListener(e -> recall());
        btnCheckIn.addActionListener(e -> checkInSelected());
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listAppointments("GET_ALL_APPOINTMENTS", DateTimeUtils.getToday(), new ClinicSocketService.ListCallback() {
            @Override
            public void onLoaded(List<Appointment> rows) {
                allList.clear();
                allList.addAll(rows);
                updateQueueTable();
            }

            @Override public void onError(String message) { UiTheme.showError(NurseQueuePanel.this, message); }
        });
    }

    private void updateQueueTable() {
        displayList.clear();
        model.setRowCount(0);
        for (Appointment a : allList) {
            displayList.add(a);
            model.addRow(new Object[]{
                    "#" + a.getQueueNumber(),
                    a.getAppointmentCode(),
                    a.getPatientName(),
                    a.getPatientPhone(),
                    a.getAppointmentType(),
                    a.getDoctorName(),
                    a.getRoomCode(),
                    a.getTimeSlot(),
                    DateTimeUtils.getStatusVietnamese(a.getStatus())
            });
        }
    }

    private void callNext() {
        for (Appointment a : displayList) {
            if (Appointment.STATUS_ARRIVED.equals(a.getStatus())) {
                currentCalling = a;
                lblCalling.setText("Đang gọi STT #" + a.getQueueNumber() + " — " + a.getPatientName()
                        + " (" + a.getRoomCode() + " · " + a.getDoctorName() + ")");
                table.setRowSelectionInterval(displayList.indexOf(a), displayList.indexOf(a));
                return;
            }
        }
        UiTheme.showInfo(this, "Không còn bệnh nhân nào đang chờ tiếp theo!");
    }

    private void checkInSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayList.size()) {
            UiTheme.showError(this, "Chọn lịch hẹn cần tiếp nhận trước.");
            return;
        }
        Appointment appointment = displayList.get(row);
        if (!Appointment.STATUS_BOOKED.equals(appointment.getStatus())) {
            UiTheme.showError(this, "Chỉ tiếp nhận lịch đang ở trạng thái Đã đặt lịch.");
            return;
        }
        JTextArea note = new JTextArea(5, 34);
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        JPanel noteForm = new JPanel(new BorderLayout(6, 6));
        noteForm.add(new JLabel("Ghi chú chuyển bác sĩ (triệu chứng, thông tin tái khám nếu có):"), BorderLayout.NORTH);
        noteForm.add(new javax.swing.JScrollPane(note), BorderLayout.CENTER);
        noteForm.setPreferredSize(new Dimension(430, 140));
        if (JOptionPane.showConfirmDialog(this, noteForm, "Tiếp nhận · " + appointment.getPatientName(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        JSONObject request = new JSONObject().put("appointmentId", appointment.getId())
                .put("intakeNotes", note.getText().trim());
        TcpClient.sendRequest("APPOINTMENT_CHECK_IN", request,
                new TcpClient.ResponseCallback() {
                    @Override public void onSuccess(JSONObject response) {
                        UiTheme.showInfo(NurseQueuePanel.this,
                                "Đã tiếp nhận bệnh nhân, ghi chú được gửi kèm cho bác sĩ và chuyển vào hàng chờ.");
                        refreshData();
                    }
                    @Override public void onError(String message) {
                        UiTheme.showError(NurseQueuePanel.this, message);
                    }
                });
    }

    private void recall() {
        if (currentCalling == null) {
            UiTheme.showError(this, "Chưa có bệnh nhân nào được gọi để gọi lại!");
            return;
        }
        currentCalling.setCallCount(currentCalling.getCallCount() + 1);
        UiTheme.showInfo(this, "Đã phát thông báo gọi lại lần " + currentCalling.getCallCount()
                + " cho STT #" + currentCalling.getQueueNumber() + " (" + currentCalling.getPatientName() + ")");
    }

}
