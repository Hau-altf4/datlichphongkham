package com.phongkham.desktop.ui;

import com.phongkham.desktop.config.ClientConfig;
import com.phongkham.desktop.models.User;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.ui.panels.ClinicOperationsPanel;
import com.phongkham.desktop.ui.panels.ClinicSchedulePanel;
import com.phongkham.desktop.ui.panels.NotificationsPanel;
import com.phongkham.desktop.ui.panels.admin.AdminAuditLogsPanel;
import com.phongkham.desktop.ui.panels.admin.AdminConfigPanel;
import com.phongkham.desktop.ui.panels.admin.AdminDashboardPanel;
import com.phongkham.desktop.ui.panels.admin.AdminDoctorsPanel;
import com.phongkham.desktop.ui.panels.admin.AdminRoomsPanel;
import com.phongkham.desktop.ui.panels.admin.AdminShiftsPanel;
import com.phongkham.desktop.ui.panels.admin.AdminUsersPanel;
import com.phongkham.desktop.ui.panels.doctor.DoctorAppointmentsPanel;
import com.phongkham.desktop.ui.panels.doctor.DoctorHomePanel;
import com.phongkham.desktop.ui.panels.doctor.DoctorSchedulePanel;
import com.phongkham.desktop.ui.panels.doctor.DoctorSlotTogglePanel;
import com.phongkham.desktop.ui.panels.owner.OwnerDashboardPanel;
import com.phongkham.desktop.ui.panels.owner.OwnerDoctorIncomePanel;
import com.phongkham.desktop.ui.panels.owner.OwnerFinancialReportPanel;
import com.phongkham.desktop.ui.panels.owner.OwnerPatientFinancePanel;
import com.phongkham.desktop.ui.panels.owner.OwnerStaffSchedulePanel;
import com.phongkham.desktop.ui.panels.patient.BookAppointmentPanel;
import com.phongkham.desktop.ui.panels.patient.PatientAppointmentsPanel;
import com.phongkham.desktop.ui.panels.patient.PatientHomePanel;
import com.phongkham.desktop.ui.panels.patient.PatientProfilePanel;
import com.phongkham.desktop.ui.panels.staff.NurseQueuePanel;
import com.phongkham.desktop.ui.panels.staff.StaffAppointmentsPanel;
import com.phongkham.desktop.ui.panels.staff.StaffCreateBookingPanel;
import com.phongkham.desktop.ui.panels.staff.StaffQueueTodayPanel;
import com.phongkham.desktop.utils.DateTimeUtils;
import com.phongkham.desktop.utils.SessionManager;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainDashboardFrame extends JFrame {
    private final SessionManager session;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final JPanel navList = new JPanel();
    private final Map<String, JPanel> panels = new LinkedHashMap<>();
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();
    private String firstKey;

    private BookAppointmentPanel sharedBookPanel;

    public MainDashboardFrame(SessionManager session) {
        super("Phòng Khám Lê Lợi — " + DateTimeUtils.getRoleVietnamese(session.getRole()) + " (" + session.getFullName() + ")");
        this.session = session;

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(1200, 760);
        setMinimumSize(new Dimension(760, 500));
        setLocationRelativeTo(null);

        TcpClient.setSessionExpiredListener(() -> {
            if (!isDisplayable()) return;
            session.logout();
            UiTheme.showError(this, "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
            returnToLogin();
        });

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                TcpClient.setSessionExpiredListener(null);
            }
        });

        buildUi();
        registerRolePanels();
        TcpClient.startHeartbeat();
        if (firstKey != null) {
            switchTo(firstKey);
        }
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout());

        // Sidebar
        JPanel sidebar = new JPanel(new BorderLayout(0, 12));
        sidebar.setBackground(UiTheme.BG_SIDEBAR);
        sidebar.setPreferredSize(new Dimension(245, 0));
        sidebar.setBorder(new EmptyBorder(18, 12, 16, 12));

        JPanel brandBox = new JPanel();
        brandBox.setLayout(new BoxLayout(brandBox, BoxLayout.Y_AXIS));
        brandBox.setOpaque(false);
        brandBox.setBorder(new EmptyBorder(0, 6, 12, 6));
        JLabel brand = new JLabel("PHÒNG KHÁM LÊ LỢI");
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font("SansSerif", Font.BOLD, 16));
        JLabel roleLbl = new JLabel(DateTimeUtils.getRoleVietnamese(session.getRole()));
        roleLbl.setForeground(new Color(212, 212, 216));
        roleLbl.setFont(UiTheme.FONT_BOLD);
        JLabel userLbl = new JLabel(session.getFullName());
        userLbl.setForeground(new Color(228, 228, 231));
        userLbl.setFont(UiTheme.FONT_SMALL);
        JLabel serverLbl = new JLabel("TCP: " + ClientConfig.getHost() + ":" + ClientConfig.getPort());
        serverLbl.setForeground(new Color(161, 161, 170));
        serverLbl.setFont(new Font("Monospaced", Font.PLAIN, 11));
        brandBox.add(brand);
        brandBox.add(Box.createVerticalStrut(6));
        brandBox.add(roleLbl);
        brandBox.add(Box.createVerticalStrut(2));
        brandBox.add(userLbl);
        brandBox.add(Box.createVerticalStrut(4));
        brandBox.add(serverLbl);

        navList.setLayout(new BoxLayout(navList, BoxLayout.Y_AXIS));
        navList.setOpaque(false);

        JPanel sideFooter = new JPanel();
        sideFooter.setLayout(new BoxLayout(sideFooter, BoxLayout.Y_AXIS));
        sideFooter.setOpaque(false);
        JButton btnChangePass = sideActionBtn("Đổi mật khẩu", UiTheme.BG_SIDEBAR_HOVER);
        btnChangePass.addActionListener(e -> new ChangePasswordDialog(this, session, false, this::returnToLogin).setVisible(true));
        JButton btnLogout = sideActionBtn("Đăng xuất", UiTheme.DANGER);
        btnLogout.addActionListener(e -> logout());
        sideFooter.add(btnChangePass);
        sideFooter.add(Box.createVerticalStrut(6));
        sideFooter.add(btnLogout);

        sidebar.add(brandBox, BorderLayout.NORTH);
        sidebar.add(navList, BorderLayout.CENTER);
        sidebar.add(sideFooter, BorderLayout.SOUTH);

        // Top utility bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Color.WHITE);
        topBar.setBorder(new EmptyBorder(10, 18, 10, 18));
        JLabel welcome = new JLabel("Xin chào, " + session.getFullName() + " (" + session.getRole() + ")");
        welcome.setFont(UiTheme.FONT_SUBTITLE);
        welcome.setForeground(UiTheme.TEXT_DARK);
        JPanel topActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topActions.setOpaque(false);
        JButton btnNotif = UiTheme.secondaryButton("Thông báo");
        btnNotif.addActionListener(e -> switchTo("NOTIFICATIONS"));
        topActions.add(btnNotif);
        topBar.add(welcome, BorderLayout.WEST);
        topBar.add(topActions, BorderLayout.EAST);

        JPanel mainArea = new JPanel(new BorderLayout());
        mainArea.add(topBar, BorderLayout.NORTH);
        mainArea.add(contentPanel, BorderLayout.CENTER);

        root.add(sidebar, BorderLayout.WEST);
        root.add(mainArea, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JButton sideActionBtn(String text, Color bg) {
        JButton b = new JButton(text);
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFont(UiTheme.FONT_BOLD);
        b.setFocusPainted(false);
        b.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(new Color(63, 63, 70), 1),
                new EmptyBorder(6, 10, 6, 10)
        ));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private void addSection(String key, String label, JPanel panel) {
        if (firstKey == null) firstKey = key;
        panels.put(key, panel);
        contentPanel.add(panel, key);

        JButton btn = new JButton(label);
        btn.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btn.setAlignmentX(LEFT_ALIGNMENT);
        btn.setFont(UiTheme.FONT_BOLD);
        btn.setForeground(new Color(228, 228, 231));
        btn.setBackground(UiTheme.BG_SIDEBAR);
        btn.setFocusPainted(false);
        btn.setBorder(new EmptyBorder(8, 12, 8, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addActionListener(e -> switchTo(key));
        navButtons.put(key, btn);
        navList.add(btn);
        navList.add(Box.createVerticalStrut(4));
    }

    private void registerRolePanels() {
        String role = session.getRole();
        switch (role) {
            case User.ROLE_DOCTOR:
                addSection("DOC_HOME", "Trang chủ Bác sĩ", new DoctorHomePanel(
                        session, () -> switchTo("DOC_APPTS"), () -> switchTo("SCHEDULE")));
                addSection("DOC_APPTS", "Danh sách ca khám", new DoctorAppointmentsPanel());
                addSection("DOC_SLOTS", "Đóng / Mở khung giờ", new DoctorSlotTogglePanel(session));
                addSection("DOC_SCHED", "Lịch làm việc & Nghỉ", new DoctorSchedulePanel(session));
                addSection("SCHEDULE", "Lịch ca phòng khám", new ClinicSchedulePanel(session));
                break;

            case User.ROLE_STAFF:
                sharedBookPanel = new BookAppointmentPanel(() -> switchTo("STAFF_APPTS"));
                addSection("STAFF_APPTS", "Quản lý lịch hẹn", new StaffAppointmentsPanel(
                        session,
                        appt -> {
                            sharedBookPanel.startReschedule(appt);
                            switchTo("BOOK_HELPER");
                        },
                        (planId, patientId, docId) -> {
                            sharedBookPanel.startStaffFollowUp(planId, patientId, docId);
                            switchTo("BOOK_HELPER");
                        }));
                addSection("STAFF_QUEUE", "Hàng chờ hôm nay", new StaffQueueTodayPanel());
                addSection("STAFF_BOOK", "Đặt lịch hộ bệnh nhân", new StaffCreateBookingPanel());
                addSection("SCHEDULE", "Lịch ca phòng khám", new ClinicSchedulePanel(session));
                // Hidden helper card for rescheduling / follow-up booking
                panels.put("BOOK_HELPER", sharedBookPanel);
                contentPanel.add(sharedBookPanel, "BOOK_HELPER");
                break;

            case User.ROLE_NURSE:
                addSection("NURSE_QUEUE", "Phụ tá · Hàng chờ bác sĩ", new NurseQueuePanel());
                addSection("SCHEDULE", "Lịch ca phòng khám", new ClinicSchedulePanel(session));
                break;

            case User.ROLE_ACCOUNTANT:
                addSection("ACC_BILLING", "Hóa đơn & Thanh toán", new StaffAppointmentsPanel(session, null, null));
                addSection("OPERATIONS", "Lương & Đối soát", new ClinicOperationsPanel(session));
                break;

            case User.ROLE_HR_MANAGER:
            case User.ROLE_OPS_MANAGER:
            case User.ROLE_FACILITY:
                addSection("OPERATIONS", "Vận hành phòng khám", new ClinicOperationsPanel(session));
                if (!User.ROLE_FACILITY.equals(role)) {
                    addSection("SCHEDULE", "Lịch ca & Phân ca", new ClinicSchedulePanel(session));
                }
                break;

            case User.ROLE_ADMIN:
                addSection("ADM_DASH", "Tổng quan & Báo cáo", new AdminDashboardPanel());
                addSection("ADM_USERS", "Quản lý tài khoản", new AdminUsersPanel());
                addSection("ADM_DOCS", "Quản lý bác sĩ", new AdminDoctorsPanel());
                addSection("ADM_ROOMS", "Quản lý phòng khám", new AdminRoomsPanel());
                addSection("ADM_SHIFTS", "Quản lý ca trực", new AdminShiftsPanel());
                addSection("ADM_CONFIG", "Cấu hình phòng khám", new AdminConfigPanel());
                addSection("ADM_AUDIT", "Nhật ký kiểm toán", new AdminAuditLogsPanel());
                break;

            case User.ROLE_OWNER:
                addSection("OWN_DASH", "Tổng quan tài chính", new OwnerDashboardPanel());
                addSection("OWN_DOC", "Thu nhập bác sĩ", new OwnerDoctorIncomePanel());
                addSection("OWN_PAT", "Viện phí & Công nợ", new OwnerPatientFinancePanel());
                addSection("OWN_REP", "Báo cáo & File TCP", new OwnerFinancialReportPanel());
                addSection("OWN_SCHED", "Lịch trực nhân sự", new OwnerStaffSchedulePanel());
                addSection("OPERATIONS", "Vận hành & Phê duyệt", new ClinicOperationsPanel(session));
                addSection("OWN_CONFIG", "Cấu hình phòng khám", new AdminConfigPanel());
                addSection("ADM_USERS", "Tài khoản & Phân quyền", new AdminUsersPanel());
                break;

            default:
                sharedBookPanel = new BookAppointmentPanel(() -> switchTo("PAT_APPTS"));
                addSection("PAT_HOME", "Trang chủ & Bác sĩ", new PatientHomePanel(docId -> {
                    sharedBookPanel.resetToNewBooking(docId);
                    switchTo("PAT_BOOK");
                }));
                addSection("PAT_BOOK", "Đặt lịch khám", sharedBookPanel);
                addSection("PAT_APPTS", "Lịch hẹn của tôi", new PatientAppointmentsPanel(appt -> {
                    sharedBookPanel.startReschedule(appt);
                    switchTo("PAT_BOOK");
                }));
                addSection("PAT_PROFILE", "Hồ sơ cá nhân", new PatientProfilePanel());
                break;
        }
        addSection("NOTIFICATIONS", "Thông báo", new NotificationsPanel());
    }

    private void switchTo(String key) {
        cardLayout.show(contentPanel, key);
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean active = entry.getKey().equals(key);
            entry.getValue().setBackground(active ? Color.WHITE : UiTheme.BG_SIDEBAR);
            entry.getValue().setForeground(active ? UiTheme.TEXT_DARK : new Color(212, 212, 216));
        }
        JPanel p = panels.get(key);
        if (p instanceof Refreshable) {
            ((Refreshable) p).refreshData();
        }
    }

    private void logout() {
        if (!UiTheme.confirm(this, "Đăng xuất", "Bạn có chắc chắn muốn đăng xuất?")) return;
        TcpClient.closeSession();
        session.logout();
        returnToLogin();
    }

    private void returnToLogin() {
        AuthFrame auth = new AuthFrame();
        auth.setVisible(true);
        dispose();
    }
}
