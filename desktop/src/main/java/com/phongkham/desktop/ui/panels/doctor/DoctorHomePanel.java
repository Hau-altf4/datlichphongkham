package com.phongkham.desktop.ui.panels.doctor;

import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.ui.Refreshable;
import com.phongkham.desktop.ui.UiTheme;
import com.phongkham.desktop.utils.DateTimeUtils;
import com.phongkham.desktop.utils.SessionManager;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;

public class DoctorHomePanel extends JPanel implements Refreshable {
    private final SessionManager session;
    private final JLabel lblTitle = new JLabel("Đang tải thông tin bác sĩ...");
    private final JLabel lblSpecialty = new JLabel(" ");
    private final JLabel lblFee = new JLabel(" ");
    private final JLabel lblExp = new JLabel(" ");
    private final JLabel lblWorking = new JLabel(" ");
    private final JLabel lblPhone = new JLabel(" ");

    public DoctorHomePanel(SessionManager session, Runnable onOpenAppointments, Runnable onOpenSchedule) {
        this.session = session;
        setLayout(new BorderLayout(12, 12));
        setBackground(UiTheme.BG_PAGE);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        add(UiTheme.sectionTitle("Trang chủ Bác sĩ"), BorderLayout.NORTH);

        JPanel card = UiTheme.cardPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblTitle.setForeground(UiTheme.PRIMARY_DARK);

        for (JLabel l : new JLabel[]{lblSpecialty, lblFee, lblExp, lblWorking, lblPhone}) {
            l.setFont(UiTheme.FONT_BODY);
            l.setForeground(UiTheme.TEXT_DARK);
        }

        card.add(lblTitle);
        card.add(Box.createVerticalStrut(10));
        card.add(lblSpecialty);
        card.add(Box.createVerticalStrut(6));
        card.add(lblFee);
        card.add(Box.createVerticalStrut(6));
        card.add(lblExp);
        card.add(Box.createVerticalStrut(6));
        card.add(lblWorking);
        card.add(Box.createVerticalStrut(6));
        card.add(lblPhone);
        card.add(Box.createVerticalStrut(18));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);
        JButton btnAppts = UiTheme.primaryButton("Mở danh sách ca khám");
        JButton btnSched = UiTheme.secondaryButton("Xem lịch trực phòng khám");
        btnAppts.addActionListener(e -> onOpenAppointments.run());
        btnSched.addActionListener(e -> onOpenSchedule.run());
        actions.add(btnAppts);
        actions.add(btnSched);
        card.add(actions);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(card, BorderLayout.NORTH);
        add(wrap, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        ClinicSocketService.listDoctors(new ClinicSocketService.CatalogCallback<>() {
            @Override
            public void onLoaded(List<Doctor> rows) {
                for (Doctor d : rows) {
                    if (d.getUserId() == session.getUserId()) {
                        lblTitle.setText(d.getDegree() + " " + d.getFullName());
                        lblSpecialty.setText("• Chuyên khoa: " + d.getSpecialtyName());
                        lblFee.setText("• Giá khám: " + DateTimeUtils.formatCurrency(d.getConsultationFee()));
                        lblExp.setText("• Kinh nghiệm: " + d.getExperienceYears() + " năm");
                        lblWorking.setText("• Lịch làm việc: " + d.getWorkingDays());
                        lblPhone.setText("• SĐT: " + session.getPhone());
                        return;
                    }
                }
                lblTitle.setText("Bác sĩ: " + session.getFullName());
            }

            @Override
            public void onError(String message) {
                UiTheme.showError(DoctorHomePanel.this, message);
            }
        });
    }
}
