package com.phongkham.server;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Giao diện Desktop Standalone (Java Swing) quản trị TCP Socket Server — Phòng Khám Lê Lợi.
 * Phong cách Midnight Navy & Medical Emerald với 4 tab:
 * 1. Server & Kết nối (Clients, Action Stats, Gói tin NHẬN/GỬI, Ngắt kết nối & Lock IP)
 * 2. Log hoạt động (Lọc mức, tìm kiếm, xuất .log/.txt/.json)
 * 3. Quản lý lỗi (Chưa xem / Đã xử lý, thống kê theo mã & action, chi tiết JSON đã che)
 * 4. CSDL Docker & File TCP (Bảng PostgreSQL thực tế & thư mục file truyền qua TCP)
 */
final class ClinicServerFrame extends JFrame implements ClinicServerMonitor.MonitorListener {
    private static final Color BG_APP = new Color(244, 248, 246);
    private static final Color BG_HEADER = Color.WHITE;
    private static final Color BG_SUBHEADER = new Color(231, 241, 236);
    private static final Color BG_CARD = Color.WHITE;
    private static final Color BORDER_SUBTLE = new Color(218, 230, 224);
    private static final Color EMERALD = new Color(22, 132, 105);
    private static final Color SKY = new Color(49, 112, 167);
    private static final Color AMBER = new Color(183, 125, 28);
    private static final Color CRIMSON = new Color(183, 65, 65);
    private static final Color TEXT_DARK = new Color(34, 63, 52);

    private final boolean tls;
    private final AtomicBoolean refreshQueued = new AtomicBoolean(false);

    // Header controls
    private JTextField txtPort;
    private JComboBox<String> cboBindHost;
    private JButton btnStart;
    private JButton btnStop;
    private JLabel lblStatusBadge;
    private JLabel lblClientCount;
    private JLabel lblDbInfo;
    private JLabel lblNetworkBanner;

    // Tab 1: Server & Kết nối
    private DefaultTableModel clientTableModel;
    private JTable tblClients;
    private JCheckBox chkAutoLock;
    private DefaultTableModel statsTableModel;
    private JTable tblStats;
    private DefaultTableModel packetTableModel;
    private JTable tblPackets;
    private JLabel lblPacketSummary;
    private final List<Long> activeClientIds = new ArrayList<>();
    private final List<String> activeClientIps = new ArrayList<>();
    private final List<ClinicServerMonitor.PacketRecord> displayedPackets = new ArrayList<>();

    // Tab 2: Log hoạt động
    private JComboBox<String> cboLogLevel;
    private JTextField txtLogSearch;
    private JCheckBox chkLogAutoScroll;
    private JLabel lblLogCount;
    private DefaultTableModel logTableModel;
    private JTable tblLogs;

    // Tab 3: Quản lý lỗi
    private JComboBox<String> cboErrorStatus;
    private JComboBox<String> cboErrorCodeFilter;
    private JLabel lblErrorSummary;
    private DefaultTableModel errorTableModel;
    private JTable tblErrors;
    private JTextArea txtErrorDetail;
    private final List<ClinicServerMonitor.ErrorEntry> displayedErrors = new ArrayList<>();
    private boolean refreshingErrors;

    // Tab 4: CSDL Docker & File TCP
    private DefaultTableModel dbTableModel;
    private JTable tblDbStats;
    private DefaultListModel<String> fileListModel;
    private JList<String> fileList;

    ClinicServerFrame(String defaultBindHost, int defaultPort, boolean tls) {
        super("SERVER — Hệ thống Quản lý Phòng khám Lê Lợi (TCP Socket + Docker PostgreSQL)");
        this.tls = tls;

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(1240, 780);
        setMinimumSize(new Dimension(1020, 660));
        setLocationRelativeTo(null);

        buildUi(defaultBindHost, defaultPort);
        ClinicServerMonitor.addListener(this);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                ClinicServerMonitor.removeListener(ClinicServerFrame.this);
                ServerMain.stopServer();
                System.exit(0);
            }
        });

        refreshView();
        refreshDbStats();
        refreshServerFiles();
    }

    private void buildUi(String defaultBindHost, int defaultPort) {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(BG_APP);

        // Top dark header
        JPanel headerWrap = new JPanel(new BorderLayout());
        headerWrap.setBackground(BG_HEADER);

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        topBar.setBackground(BG_HEADER);
        topBar.setBorder(new EmptyBorder(4, 10, 2, 10));

        JLabel title = new JLabel("Phòng khám Lê Lợi");
        title.setForeground(TEXT_DARK);
        title.setFont(new Font("SansSerif", Font.BOLD, 19));
        topBar.add(title);
        topBar.add(Box.createHorizontalStrut(10));

        topBar.add(darkLabel("Cổng TCP:"));
        txtPort = new JTextField(String.valueOf(defaultPort), 5);
        txtPort.setFont(new Font("Monospaced", Font.BOLD, 13));
        topBar.add(txtPort);

        topBar.add(darkLabel("Bind:"));
        cboBindHost = new JComboBox<>(new String[]{"0.0.0.0", "127.0.0.1"});
        cboBindHost.setSelectedItem(defaultBindHost);
        topBar.add(cboBindHost);

        btnStart = pillButton("Khởi động", EMERALD);
        btnStart.addActionListener(e -> startServer());
        btnStop = pillButton("Dừng", CRIMSON);
        btnStop.addActionListener(e -> {
            ServerMain.stopServer();
            refreshView();
        });
        topBar.add(btnStart);
        topBar.add(btnStop);

        lblStatusBadge = new JLabel("● ĐANG KHỞI TẠO");
        lblStatusBadge.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblStatusBadge.setForeground(AMBER);
        topBar.add(Box.createHorizontalStrut(8));
        topBar.add(lblStatusBadge);

        lblClientCount = darkLabel("Số client: 0");
        lblClientCount.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblClientCount.setForeground(EMERALD);
        topBar.add(Box.createHorizontalStrut(8));
        topBar.add(lblClientCount);

        lblDbInfo = darkLabel("CSDL: " + ClinicStore.displayDatabaseUrl());
        lblDbInfo.setFont(new Font("Monospaced", Font.PLAIN, 11));
        lblDbInfo.setForeground(TEXT_DARK);
        topBar.add(Box.createHorizontalStrut(8));
        topBar.add(lblDbInfo);

        JPanel infoStrip = new JPanel(new BorderLayout());
        infoStrip.setBackground(BG_SUBHEADER);
        infoStrip.setBorder(new EmptyBorder(6, 16, 6, 16));
        lblNetworkBanner = new JLabel();
        lblNetworkBanner.setForeground(TEXT_DARK);
        lblNetworkBanner.setFont(new Font("SansSerif", Font.PLAIN, 12));
        infoStrip.add(lblNetworkBanner, BorderLayout.CENTER);

        headerWrap.add(topBar, BorderLayout.NORTH);
        headerWrap.add(infoStrip, BorderLayout.SOUTH);
        root.add(headerWrap, BorderLayout.NORTH);

        // Tabs
        JTabbedPane tabs = new JTabbedPane(JTabbedPane.LEFT);
        tabs.setFont(new Font("SansSerif", Font.BOLD, 13));
        tabs.setBackground(BG_APP);
        tabs.setForeground(TEXT_DARK);
        tabs.setBorder(new EmptyBorder(8, 10, 10, 10));
        tabs.addTab("Tổng quan", buildServerTab());
        tabs.addTab("Nhật ký", buildLogTab());
        tabs.addTab("Sự cố", buildErrorTab());
        tabs.addTab("Dữ liệu & tệp", buildDatabaseAndFilesTab());

        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildServerTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(BG_APP);
        panel.setBorder(new EmptyBorder(8, 6, 6, 6));

        // Top Left: Connected clients
        JPanel clientCard = card("Client đang kết nối (mỗi socket một luồng phục vụ)");
        String[] clientCols = {"ID", "Socket client (IP:cổng)", "Socket server (IP:cổng)",
                "Tài khoản", "Vai trò", "Kết nối lúc", "Số gói nhận", "Trạng thái IP"};
        clientTableModel = readOnlyModel(clientCols);
        tblClients = styledTable(clientTableModel);
        tblClients.getColumnModel().getColumn(0).setMaxWidth(45);
        tblClients.getColumnModel().getColumn(7).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                String s = String.valueOf(v);
                if (!sel) {
                    if (s.contains("KHÓA")) {
                        comp.setForeground(CRIMSON);
                        comp.setBackground(new Color(255, 228, 230));
                    } else {
                        comp.setForeground(new Color(5, 150, 105));
                        comp.setBackground(r % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
                    }
                }
                return comp;
            }
        });

        JPanel clientActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        clientActions.setOpaque(false);
        JButton btnDisconnect = pillButton("Ngắt client đã chọn", new Color(71, 85, 105));
        btnDisconnect.addActionListener(e -> disconnectSelectedClient());
        JButton btnLockIp = pillButton("Khóa IP", CRIMSON);
        btnLockIp.addActionListener(e -> lockSelectedIp());
        JButton btnUnlockIp = pillButton("Mở khóa IP", EMERALD);
        btnUnlockIp.addActionListener(e -> unlockSelectedIp());
        chkAutoLock = new JCheckBox("Tự động khóa IP (>=10 lỗi)", ClinicServerMonitor.isAutoLockEnabled());
        chkAutoLock.setOpaque(false);
        chkAutoLock.addActionListener(e -> ClinicServerMonitor.setAutoLockEnabled(chkAutoLock.isSelected()));

        clientActions.add(btnDisconnect);
        clientActions.add(btnLockIp);
        clientActions.add(btnUnlockIp);
        clientActions.add(chkAutoLock);

        clientCard.add(new JScrollPane(tblClients), BorderLayout.CENTER);
        clientCard.add(clientActions, BorderLayout.SOUTH);

        // Top Right: Action stats
        JPanel statsCard = card("Thống kê yêu cầu theo action");
        statsTableModel = readOnlyModel(new String[]{"Action", "Số yêu cầu", "Số lỗi", "TB (ms)"});
        tblStats = styledTable(statsTableModel);
        statsCard.add(new JScrollPane(tblStats), BorderLayout.CENTER);

        JSplitPane topSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, clientCard, statsCard);
        topSplit.setResizeWeight(0.62);
        topSplit.setBorder(null);

        // Bottom: Socket packet stream
        JPanel pktCard = card("Gói tin qua socket (NHẬN = client gửi yêu cầu, GỬI = server trả kết quả / file)");
        JPanel pktTop = new JPanel(new BorderLayout());
        pktTop.setOpaque(false);
        lblPacketSummary = new JLabel("Đã nhận 0 gói (0 byte), đã gửi 0 gói (0 byte)");
        lblPacketSummary.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblPacketSummary.setForeground(new Color(51, 65, 85));
        JButton btnClearPkt = pillButton("Xóa gói tin", new Color(100, 116, 139));
        btnClearPkt.addActionListener(e -> ClinicServerMonitor.clearPacketLogs());
        pktTop.add(lblPacketSummary, BorderLayout.WEST);
        pktTop.add(btnClearPkt, BorderLayout.EAST);

        packetTableModel = readOnlyModel(new String[]{
                "Thời điểm", "Chiều", "Socket client", "Loại", "Action / Event", "Byte", "Nội dung gói (JSON đã che)"
        });
        tblPackets = styledTable(packetTableModel);
        tblPackets.getColumnModel().getColumn(0).setMaxWidth(95);
        tblPackets.getColumnModel().getColumn(1).setMaxWidth(65);
        tblPackets.getColumnModel().getColumn(3).setMaxWidth(85);
        tblPackets.getColumnModel().getColumn(5).setMaxWidth(65);
        tblPackets.getColumnModel().getColumn(1).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                String dir = String.valueOf(v);
                if (!sel) {
                    comp.setForeground("NHẬN".equals(dir) ? new Color(3, 105, 161) : new Color(5, 150, 105));
                    comp.setBackground(r % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
                }
                setFont(getFont().deriveFont(Font.BOLD));
                return comp;
            }
        });
        tblPackets.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && tblPackets.getSelectedRow() >= 0) {
                    int row = tblPackets.getSelectedRow();
                    if (row < displayedPackets.size()) {
                        ClinicServerMonitor.PacketRecord p = displayedPackets.get(row);
                        JTextArea area = new JTextArea(p.payload);
                        area.setEditable(false);
                        area.setLineWrap(true);
                        area.setWrapStyleWord(true);
                        area.setFont(new Font("Monospaced", Font.PLAIN, 12));
                        JScrollPane sp = new JScrollPane(area);
                        sp.setPreferredSize(new Dimension(620, 260));
                        JOptionPane.showMessageDialog(ClinicServerFrame.this, sp,
                                p.direction + " · " + p.action + " (" + p.bytes + " bytes)", JOptionPane.INFORMATION_MESSAGE);
                    }
                }
            }
        });

        JPanel pktCenter = new JPanel(new BorderLayout(0, 6));
        pktCenter.setOpaque(false);
        pktCenter.add(pktTop, BorderLayout.NORTH);
        pktCenter.add(new JScrollPane(tblPackets), BorderLayout.CENTER);
        pktCard.add(pktCenter, BorderLayout.CENTER);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topSplit, pktCard);
        mainSplit.setResizeWeight(0.42);
        mainSplit.setBorder(null);
        panel.add(mainSplit, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildLogTab() {
        JPanel panel = card("Nhật ký hoạt động TCP Server");
        panel.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        toolbar.setOpaque(false);
        cboLogLevel = new JComboBox<>(new String[]{"Tất cả", "INFO", "WARN", "ERROR"});
        cboLogLevel.addActionListener(e -> refreshLogs());

        txtLogSearch = new JTextField(20);
        txtLogSearch.getDocument().addDocumentListener(simpleDocListener(this::refreshLogs));
        chkLogAutoScroll = new JCheckBox("Tự cuộn", true);
        chkLogAutoScroll.setOpaque(false);

        JButton btnExpLog = pillButton("Xuất .log", SKY);
        JButton btnExpTxt = pillButton("Xuất .txt", SKY);
        JButton btnExpJson = pillButton("Xuất .json", SKY);
        JButton btnClear = pillButton("Xóa màn hình", new Color(100, 116, 139));
        lblLogCount = new JLabel("Hiển thị 0 / 0");

        btnExpLog.addActionListener(e -> exportActivity("log"));
        btnExpTxt.addActionListener(e -> exportActivity("txt"));
        btnExpJson.addActionListener(e -> exportActivity("json"));
        btnClear.addActionListener(e -> ClinicServerMonitor.clearActivityLogs());

        toolbar.add(new JLabel("Mức:"));
        toolbar.add(cboLogLevel);
        toolbar.add(new JLabel("Tìm (action, tài khoản, IP, nội dung):"));
        toolbar.add(txtLogSearch);
        toolbar.add(chkLogAutoScroll);
        toolbar.add(btnExpLog);
        toolbar.add(btnExpTxt);
        toolbar.add(btnExpJson);
        toolbar.add(btnClear);
        toolbar.add(lblLogCount);

        logTableModel = readOnlyModel(new String[]{
                "Thời gian", "Mức", "IP", "Tài khoản", "Action", "Request", "KQ", "Mã lỗi", "ms", "Nội dung"
        });
        tblLogs = styledTable(logTableModel);
        tblLogs.getColumnModel().getColumn(1).setMaxWidth(65);
        tblLogs.getColumnModel().getColumn(6).setMaxWidth(60);
        tblLogs.getColumnModel().getColumn(8).setMaxWidth(55);
        tblLogs.getColumnModel().getColumn(1).setCellRenderer(levelRenderer());

        panel.add(toolbar, BorderLayout.NORTH);
        panel.add(new JScrollPane(tblLogs), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildErrorTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBackground(BG_APP);
        panel.setBorder(new EmptyBorder(8, 6, 6, 6));

        JPanel top = card(null);
        top.setLayout(new BorderLayout(6, 6));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bar.setOpaque(false);
        cboErrorStatus = new JComboBox<>(new String[]{"Tất cả", "Chưa xem", "Đã xử lý"});
        cboErrorStatus.addActionListener(e -> refreshErrors());
        cboErrorCodeFilter = new JComboBox<>(new String[]{
                "Tất cả", "UNAUTHENTICATED", "FORBIDDEN", "VALIDATION_ERROR", "CONFLICT",
                "BUSINESS_RULE", "IP_BLOCKED", "RATE_LIMIT", "IO_ERROR", "INTERNAL_ERROR"
        });
        cboErrorCodeFilter.addActionListener(e -> refreshErrors());

        JButton btnHandled = pillButton("Đánh dấu đã xử lý", EMERALD);
        JButton btnExpLog = pillButton("Xuất .log", SKY);
        JButton btnExpTxt = pillButton("Xuất .txt", SKY);
        JButton btnExpJson = pillButton("Xuất .json", SKY);
        JButton btnClear = pillButton("Xóa log lỗi", new Color(100, 116, 139));

        btnHandled.addActionListener(e -> markSelectedErrorHandled());
        btnExpLog.addActionListener(e -> exportErrors("log"));
        btnExpTxt.addActionListener(e -> exportErrors("txt"));
        btnExpJson.addActionListener(e -> exportErrors("json"));
        btnClear.addActionListener(e -> ClinicServerMonitor.clearErrorLogs());

        bar.add(new JLabel("Trạng thái:"));
        bar.add(cboErrorStatus);
        bar.add(new JLabel("Mã lỗi:"));
        bar.add(cboErrorCodeFilter);
        bar.add(btnHandled);
        bar.add(btnExpLog);
        bar.add(btnExpTxt);
        bar.add(btnExpJson);
        bar.add(btnClear);

        lblErrorSummary = new JLabel("Tổng: 0 (chưa xử lý 0)");
        lblErrorSummary.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblErrorSummary.setBorder(new EmptyBorder(2, 6, 4, 6));

        top.add(bar, BorderLayout.NORTH);
        top.add(lblErrorSummary, BorderLayout.SOUTH);

        errorTableModel = readOnlyModel(new String[]{
                "Thời gian", "Mức", "IP", "Tài khoản", "Action", "Request", "KQ", "Mã lỗi", "ms", "Nội dung", "Trạng thái"
        });
        tblErrors = styledTable(errorTableModel);
        tblErrors.getColumnModel().getColumn(1).setCellRenderer(levelRenderer());
        tblErrors.getColumnModel().getColumn(10).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                String s = String.valueOf(v);
                if (!sel) {
                    if ("Chưa xem".equals(s)) {
                        comp.setForeground(CRIMSON);
                        comp.setBackground(new Color(255, 228, 230));
                    } else {
                        comp.setForeground(new Color(5, 150, 105));
                        comp.setBackground(new Color(209, 250, 229));
                    }
                }
                setFont(getFont().deriveFont(Font.BOLD));
                return comp;
            }
        });
        tblErrors.getSelectionModel().addListSelectionListener(e -> {
            if (!refreshingErrors && !e.getValueIsAdjusting() && tblErrors.getSelectedRow() >= 0) {
                int r = tblErrors.getSelectedRow();
                if (r < displayedErrors.size()) {
                    ClinicServerMonitor.ErrorEntry err = displayedErrors.get(r);
                    txtErrorDetail.setText(String.format(
                            "Mã lỗi    : %s%nAction    : %s%nTài khoản : %s%nIP        : %s%nThời gian : %s%nRequestID : %s%nNội dung  : %s%n%n%s",
                            err.errorCode,
                            err.action,
                            err.account.isEmpty() ? "-" : err.account,
                            err.ip,
                            err.time,
                            err.requestId.isEmpty() ? "-" : err.requestId,
                            err.message,
                            err.maskedRequest.isEmpty() ? "(Không có payload)" : err.maskedRequest
                    ));
                    txtErrorDetail.setCaretPosition(0);
                }
            }
        });

        txtErrorDetail = new JTextArea(7, 40);
        txtErrorDetail.setEditable(false);
        txtErrorDetail.setBackground(new Color(15, 23, 42));
        txtErrorDetail.setForeground(new Color(226, 232, 240));
        txtErrorDetail.setFont(new Font("Monospaced", Font.PLAIN, 12));
        txtErrorDetail.setLineWrap(true);
        txtErrorDetail.setWrapStyleWord(true);
        JScrollPane detailScroll = new JScrollPane(txtErrorDetail);
        detailScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        detailScroll.setBorder(BorderFactory.createTitledBorder("Chi tiết lỗi (dữ liệu yêu cầu nhạy cảm đã che)"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(tblErrors), detailScroll);
        split.setResizeWeight(0.65);
        split.setBorder(null);

        panel.add(top, BorderLayout.NORTH);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildDatabaseAndFilesTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(BG_APP);
        panel.setBorder(new EmptyBorder(8, 6, 6, 6));

        JPanel dbCard = card("Cơ sở dữ liệu Docker PostgreSQL (" + ClinicStore.displayDatabaseUrl() + ")");
        dbTableModel = readOnlyModel(new String[]{"Bảng (Table)", "Số dòng (Rows)"});
        tblDbStats = styledTable(dbTableModel);
        JButton btnRefreshDb = pillButton("Làm mới thống kê CSDL", EMERALD);
        btnRefreshDb.addActionListener(e -> refreshDbStats());
        JPanel dbFoot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        dbFoot.setOpaque(false);
        dbFoot.add(btnRefreshDb);
        dbCard.add(new JScrollPane(tblDbStats), BorderLayout.CENTER);
        dbCard.add(dbFoot, BorderLayout.SOUTH);

        JPanel fileCard = card("Thư mục File truyền qua TCP (" + ClinicServerMonitor.serverFilesDirectory() + ")");
        fileListModel = new DefaultListModel<>();
        fileList = new JList<>(fileListModel);
        fileList.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JPanel fileFoot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        fileFoot.setOpaque(false);
        JButton btnViewFile = pillButton("Xem nội dung", SKY);
        btnViewFile.addActionListener(e -> previewSelectedFile());
        JButton btnRefreshFiles = pillButton("Làm mới DS File", new Color(71, 85, 105));
        btnRefreshFiles.addActionListener(e -> refreshServerFiles());
        fileFoot.add(btnViewFile);
        fileFoot.add(btnRefreshFiles);
        fileCard.add(new JScrollPane(fileList), BorderLayout.CENTER);
        fileCard.add(fileFoot, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, dbCard, fileCard);
        split.setResizeWeight(0.55);
        split.setBorder(null);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private void startServer() {
        int port;
        try {
            port = Integer.parseInt(txtPort.getText().trim());
            if (port < 1 || port > 65535) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Cổng TCP phải từ 1 đến 65535.", "Lỗi", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String host = String.valueOf(cboBindHost.getSelectedItem());
        ServerMain.startServerAsync(host, port, tls);
        refreshView();
    }

    private void disconnectSelectedClient() {
        int r = tblClients.getSelectedRow();
        if (r < 0 || r >= activeClientIds.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một client đang kết nối.");
            return;
        }
        ClinicServerMonitor.disconnectSocket(activeClientIds.get(r));
    }

    private void lockSelectedIp() {
        int r = tblClients.getSelectedRow();
        String ip = (r >= 0 && r < activeClientIps.size())
                ? activeClientIps.get(r)
                : JOptionPane.showInputDialog(this, "Nhập địa chỉ IP cần khóa:");
        if (ip == null || ip.isBlank()) return;
        String reason = JOptionPane.showInputDialog(this, "Lý do khóa IP " + ip + ":", "Vi phạm / Spam gói tin");
        if (reason == null) return;
        ClinicServerMonitor.lockIp(ip, reason);
    }

    private void unlockSelectedIp() {
        int r = tblClients.getSelectedRow();
        String ip = (r >= 0 && r < activeClientIps.size())
                ? activeClientIps.get(r)
                : JOptionPane.showInputDialog(this, "Nhập địa chỉ IP cần mở khóa:");
        if (ip == null || ip.isBlank()) return;
        ClinicServerMonitor.unlockIp(ip);
    }

    private void markSelectedErrorHandled() {
        int r = tblErrors.getSelectedRow();
        if (r < 0 || r >= displayedErrors.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn một dòng lỗi.");
            return;
        }
        ClinicServerMonitor.markErrorHandled(displayedErrors.get(r).id);
    }

    private void exportActivity(String ext) {
        Path out = ClinicServerMonitor.serverFilesDirectory().resolve("server-activity-log." + ext);
        try {
            String saved = ClinicServerMonitor.exportActivityLogs(out, ext);
            refreshServerFiles();
            JOptionPane.showMessageDialog(this, "Đã xuất log hoạt động ra:\n" + saved);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Lỗi xuất file: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportErrors(String ext) {
        Path out = ClinicServerMonitor.serverFilesDirectory().resolve("server-error-log." + ext);
        try {
            String saved = ClinicServerMonitor.exportErrors(out, ext);
            refreshServerFiles();
            JOptionPane.showMessageDialog(this, "Đã xuất log lỗi ra:\n" + saved);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Lỗi xuất file: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void previewSelectedFile() {
        String name = fileList.getSelectedValue();
        if (name == null) return;
        String cleanName = name.contains(" (") ? name.substring(0, name.lastIndexOf(" (")) : name;
        Path target = ClinicServerMonitor.serverFilesDirectory().resolve(cleanName);
        try {
            String text = Files.readString(target, StandardCharsets.UTF_8);
            JTextArea area = new JTextArea(text);
            area.setEditable(false);
            area.setFont(new Font("Monospaced", Font.PLAIN, 12));
            JScrollPane sp = new JScrollPane(area);
            sp.setPreferredSize(new Dimension(640, 360));
            JOptionPane.showMessageDialog(this, sp, cleanName, JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Không đọc được file: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override
    public void onMonitorChanged() {
        if (refreshQueued.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(() -> {
                refreshQueued.set(false);
                refreshView();
            });
        }
    }

    private void refreshView() {
        boolean running = ServerMain.isServerRunning();
        String bindHost = ServerMain.currentBindHost();
        int port = ServerMain.currentPort();

        txtPort.setEnabled(!running);
        cboBindHost.setEnabled(!running);
        btnStart.setEnabled(!running);
        btnStop.setEnabled(running);
        if (running) {
            lblStatusBadge.setText("● Đang chạy");
            lblStatusBadge.setForeground(EMERALD);
        } else {
            lblStatusBadge.setText("● Đã dừng");
            lblStatusBadge.setForeground(CRIMSON);
        }
        lblClientCount.setText("Số client: " + ClinicServerMonitor.activeConnections()
                + " (tổng kết nối: " + ClinicServerMonitor.totalConnections()
                + " · IP khóa: " + ClinicServerMonitor.lockedIpCount() + ")");
        lblNetworkBanner.setText("IP máy server: " + ClinicServerMonitor.detectLanIps()
                + "    |    Socket phục vụ (ServerSocket): " + bindHost + ":" + port
                + " — Desktop client kết nối tới <IP máy server>:" + port
                + (tls ? " [TLS]" : " [TCP Plain]"));

        refreshClients();
        refreshActionStats();
        refreshPackets();
        refreshLogs();
        refreshErrors();
    }

    private void refreshClients() {
        int sel = tblClients.getSelectedRow();
        clientTableModel.setRowCount(0);
        activeClientIds.clear();
        activeClientIps.clear();
        for (ClinicServerMonitor.ActiveSocketSession s : ClinicServerMonitor.snapshotActiveSockets()) {
            activeClientIds.add(s.id);
            activeClientIps.add(s.clientIp);
            clientTableModel.addRow(new Object[]{
                    s.id,
                    s.clientEndpoint,
                    s.serverEndpoint,
                    s.account,
                    s.role,
                    s.connectedAt,
                    s.receivedPackets.get(),
                    ClinicServerMonitor.isIpLocked(s.clientIp) ? "ĐÃ KHÓA" : "Đang mở"
            });
        }
        if (sel >= 0 && sel < clientTableModel.getRowCount()) {
            tblClients.setRowSelectionInterval(sel, sel);
        }
    }

    private void refreshActionStats() {
        statsTableModel.setRowCount(0);
        for (ClinicServerMonitor.ActionStat st : ClinicServerMonitor.snapshotActionStats()) {
            long reqs = st.requests.get();
            long avg = reqs == 0 ? 0 : st.totalMs.get() / reqs;
            statsTableModel.addRow(new Object[]{st.action, reqs, st.errors.get(), avg});
        }
    }

    private void refreshPackets() {
        lblPacketSummary.setText(String.format("Đã nhận %d gói (%d byte), đã gửi %d gói (%d byte) · File TCP: %d",
                ClinicServerMonitor.receivedPacketCount(), ClinicServerMonitor.receivedBytes(),
                ClinicServerMonitor.sentPacketCount(), ClinicServerMonitor.sentBytes(),
                ClinicServerMonitor.filePackets()));
        packetTableModel.setRowCount(0);
        displayedPackets.clear();
        for (ClinicServerMonitor.PacketRecord p : ClinicServerMonitor.snapshotPackets()) {
            displayedPackets.add(p);
            packetTableModel.addRow(new Object[]{p.time, p.direction, p.clientEndpoint, p.type, p.action, p.bytes, p.payload});
        }
    }

    private void refreshLogs() {
        String level = String.valueOf(cboLogLevel.getSelectedItem());
        String q = txtLogSearch.getText().trim().toLowerCase(Locale.ROOT);
        List<ClinicServerMonitor.LogEntry> all = ClinicServerMonitor.snapshotActivityLogs();
        logTableModel.setRowCount(0);
        int shown = 0;
        for (ClinicServerMonitor.LogEntry e : all) {
            if (!"Tất cả".equals(level) && !level.equals(e.level)) continue;
            if (!q.isEmpty()) {
                String hay = (e.action + " " + e.account + " " + e.ip + " " + e.message + " " + e.errorCode).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            shown++;
            logTableModel.addRow(new Object[]{e.time, e.level, e.ip, e.account, e.action, e.requestId, e.result, e.errorCode, e.durationMs, e.message});
        }
        lblLogCount.setText("Hiển thị " + shown + " / " + all.size());
        if (chkLogAutoScroll.isSelected() && shown > 0) {
            tblLogs.scrollRectToVisible(tblLogs.getCellRect(shown - 1, 0, true));
        }
    }

    private void refreshErrors() {
        String statusFilter = String.valueOf(cboErrorStatus.getSelectedItem());
        String codeFilter = String.valueOf(cboErrorCodeFilter.getSelectedItem());
        List<ClinicServerMonitor.ErrorEntry> all = ClinicServerMonitor.snapshotErrors();
        long unhandled = all.stream().filter(e -> "Chưa xem".equals(e.status)).count();
        Map<String, Integer> byCode = ClinicServerMonitor.errorCountsByCode();
        Map<String, Integer> byAction = ClinicServerMonitor.errorCountsByAction();
        lblErrorSummary.setText("Tổng: " + all.size() + " (chưa xử lý " + unhandled + ")  |  Theo mã lỗi: " + byCode
                + "  |  Theo action: " + byAction);

        int selectedRow = tblErrors.getSelectedRow();
        long selectedErrorId = selectedRow >= 0 && selectedRow < displayedErrors.size()
                ? displayedErrors.get(selectedRow).id : -1;
        refreshingErrors = true;
        errorTableModel.setRowCount(0);
        displayedErrors.clear();
        for (ClinicServerMonitor.ErrorEntry e : all) {
            if (!"Tất cả".equals(statusFilter) && !statusFilter.equals(e.status)) continue;
            if (!"Tất cả".equals(codeFilter) && !codeFilter.equals(e.errorCode)) continue;
            displayedErrors.add(e);
            errorTableModel.addRow(new Object[]{
                    e.time, e.level, e.ip, e.account, e.action, e.requestId,
                    e.result, e.errorCode, e.durationMs, e.message, e.status
            });
        }
        int selectedIndex = -1;
        for (int i = 0; i < displayedErrors.size(); i++) {
            if (displayedErrors.get(i).id == selectedErrorId) {
                selectedIndex = i;
                break;
            }
        }
        if (selectedIndex >= 0) tblErrors.setRowSelectionInterval(selectedIndex, selectedIndex);
        refreshingErrors = false;
    }

    private void refreshDbStats() {
        dbTableModel.setRowCount(0);
        if (ClinicStore.isPostgres()) {
            for (String[] row : ClinicPostgresStore.tableStats()) {
                dbTableModel.addRow(row);
            }
        } else {
            dbTableModel.addRow(new String[]{"SQLite Mode", ClinicStore.databasePath().toString()});
        }
    }

    private void refreshServerFiles() {
        fileListModel.clear();
        Path dir = ClinicServerMonitor.serverFilesDirectory();
        try (var stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .sorted()
                    .forEach(p -> {
                        try {
                            fileListModel.addElement(p.getFileName() + " (" + Files.size(p) + " bytes)");
                        } catch (IOException e) {
                            fileListModel.addElement(p.getFileName().toString());
                        }
                    });
        } catch (IOException ignored) {}
    }

    private static JPanel card(String title) {
        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBackground(BG_CARD);
        if (title != null) {
            p.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                    new EmptyBorder(8, 10, 8, 10)
            ));
            JLabel lbl = new JLabel(title);
            lbl.setFont(new Font("SansSerif", Font.BOLD, 13));
            lbl.setForeground(TEXT_DARK);
            p.add(lbl, BorderLayout.NORTH);
        } else {
            p.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                    new EmptyBorder(6, 8, 6, 8)
            ));
        }
        return p;
    }

    private static JLabel darkLabel(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(TEXT_DARK);
        l.setFont(new Font("SansSerif", Font.PLAIN, 12));
        return l;
    }

    private static JButton pillButton(String text, Color bg) {
        JButton b = new JButton(text);
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFont(new Font("SansSerif", Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(6, 12, 6, 12));
        return b;
    }

    private static DefaultTableModel readOnlyModel(String[] cols) {
        return new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    private static JTable styledTable(DefaultTableModel model) {
        JTable tbl = new JTable(model);
        tbl.setRowHeight(25);
        tbl.setFont(new Font("SansSerif", Font.PLAIN, 12));
        tbl.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        tbl.getTableHeader().setBackground(new Color(231, 241, 236));
        tbl.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tbl.setGridColor(BORDER_SUBTLE);
        tbl.setShowVerticalLines(false);
        tbl.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                if (!sel) comp.setBackground(r % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
                if (comp instanceof JComponent) ((JComponent) comp).setBorder(new EmptyBorder(0, 6, 0, 6));
                return comp;
            }
        });
        return tbl;
    }

    private static DefaultTableCellRenderer levelRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                String lvl = String.valueOf(v);
                if (!sel) {
                    comp.setBackground(r % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
                    if ("ERROR".equals(lvl)) comp.setForeground(CRIMSON);
                    else if ("WARN".equals(lvl)) comp.setForeground(new Color(180, 83, 9));
                    else comp.setForeground(new Color(15, 118, 110));
                }
                setFont(getFont().deriveFont(Font.BOLD));
                return comp;
            }
        };
    }

    private static DocumentListener simpleDocListener(Runnable r) {
        return new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { r.run(); }
            @Override public void removeUpdate(DocumentEvent e) { r.run(); }
            @Override public void changedUpdate(DocumentEvent e) { r.run(); }
        };
    }
}
