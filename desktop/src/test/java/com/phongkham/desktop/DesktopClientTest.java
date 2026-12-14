package com.phongkham.desktop;

import com.phongkham.desktop.config.ClientConfig;
import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.models.ClinicRoom;
import com.phongkham.desktop.models.Invoice;
import com.phongkham.desktop.models.PrescriptionItem;
import com.phongkham.desktop.models.TimeSlot;
import com.phongkham.desktop.models.User;
import com.phongkham.desktop.network.ClinicSocketService;
import com.phongkham.desktop.network.TcpClient;
import com.phongkham.desktop.utils.DateTimeUtils;
import com.phongkham.desktop.utils.SessionManager;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class DesktopClientTest {
    @Test
    public void sessionAndFormattingWork() {
        SessionManager session = new SessionManager();
        assertFalse(session.isLoggedIn());

        User user = new User();
        user.setId(7);
        user.setFullName("Nguyễn Văn Test");
        user.setEmail("test@phongkham.vn");
        user.setPhone("0901234567");
        user.setRole(User.ROLE_DOCTOR);
        session.createLoginSession(user);

        assertTrue(session.isLoggedIn());
        assertEquals(7, session.getUserId());
        assertEquals("Nguyễn Văn Test", session.getFullName());
        assertEquals(User.ROLE_DOCTOR, session.getRole());

        session.logout();
        assertFalse(session.isLoggedIn());

        assertEquals("Đã đặt lịch", DateTimeUtils.getStatusVietnamese("BOOKED"));
        assertEquals("Đã tiếp nhận", DateTimeUtils.getStatusVietnamese("ARRIVED"));
        assertEquals("Đang khám", DateTimeUtils.getStatusVietnamese("IN_PROGRESS"));
        assertEquals("Bác sĩ", DateTimeUtils.getRoleVietnamese("DOCTOR"));
        assertTrue(DateTimeUtils.formatCurrency(250000).contains("250"));
    }

    @Test
    public void dtoReadersParseServerPayloads() {
        JSONArray appts = new JSONArray().put(new JSONObject()
                .put("id", 11)
                .put("appointmentCode", "PK-2026-1001")
                .put("patientName", "Trần Bình")
                .put("doctorName", "BS. Lê An")
                .put("status", "ARRIVED")
                .put("queueNumber", 3));
        Appointment appt = ClinicSocketService.readAppointment(appts.getJSONObject(0));
        assertEquals("PK-2026-1001", appt.getAppointmentCode());
        assertEquals(3, appt.getQueueNumber());
        assertEquals(Appointment.STATUS_ARRIVED, appt.getStatus());

        JSONArray rooms = new JSONArray().put(new JSONObject()
                .put("code", "P101").put("name", "Phòng Khám 1").put("type", "CLINIC").put("status", "ACTIVE"));
        List<ClinicRoom> roomList = ClinicSocketService.readRooms(rooms);
        assertEquals(1, roomList.size());
        assertEquals("P101", roomList.get(0).getMaPhong());

        JSONArray invs = new JSONArray().put(new JSONObject()
                .put("id", 1).put("appointmentId", 11).put("appointmentCode", "PK-2026-1001")
                .put("consultationFee", 150000).put("medicineFee", 50000).put("testFee", 0)
                .put("totalAmount", 200000).put("status", "PAID"));
        List<Invoice> invList = ClinicSocketService.readInvoices(invs);
        assertEquals(200000.0, invList.get(0).getTotalAmount(), 0.01);

        JSONArray rx = new JSONArray().put(new JSONObject()
                .put("name", "Paracetamol").put("quantity", 10).put("unit", "viên")
                .put("dosage", "1v x 2").put("instructions", "Sau ăn"));
        List<PrescriptionItem> rxList = ClinicSocketService.readPrescription(rx);
        assertEquals("Paracetamol", rxList.get(0).getMedicineName());

        JSONArray slots = new JSONArray().put(new JSONObject()
                .put("id", 5).put("doctorId", 2).put("assignmentId", 9)
                .put("date", "2026-12-20").put("slotTime", "08:00 - 08:30")
                .put("maxPatients", 3).put("bookedPatients", 1).put("isAvailable", true));
        List<TimeSlot> slotList = ClinicSocketService.readTimeSlots(slots);
        assertTrue(slotList.get(0).isAvailable());
    }

    @Test
    public void tcpClientRoundTripAndFileDownloadWork() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))) {
            int port = server.getLocalPort();
            ClientConfig.configure("127.0.0.1", port, false);
            TcpClient.setSessionToken("test-token");

            Thread acceptor = new Thread(() -> {
                try {
                    // 1. JSON request
                    try (Socket s1 = server.accept();
                         BufferedReader in = new BufferedReader(new InputStreamReader(s1.getInputStream(), StandardCharsets.UTF_8));
                         BufferedWriter out = new BufferedWriter(new OutputStreamWriter(s1.getOutputStream(), StandardCharsets.UTF_8))) {
                        JSONObject req = new JSONObject(in.readLine());
                        JSONObject resp = new JSONObject()
                                .put("requestId", req.getString("requestId"))
                                .put("status", "SUCCESS")
                                .put("echoAction", req.getString("action"));
                        out.write(resp.toString());
                        out.write('\n');
                        out.flush();
                    }

                    // 2. Binary FILE response
                    try (Socket s2 = server.accept();
                         BufferedReader in = new BufferedReader(new InputStreamReader(s2.getInputStream(), StandardCharsets.UTF_8))) {
                        in.readLine();
                        byte[] payload = "Bao cao phong kham\nTong: 100000 VND\n".getBytes(StandardCharsets.UTF_8);
                        OutputStream out = s2.getOutputStream();
                        out.write(("FILE:report-test.txt:" + payload.length + "\n").getBytes(StandardCharsets.UTF_8));
                        out.write(payload);
                        out.flush();
                    }
                } catch (Exception ignored) {}
            });
            acceptor.setDaemon(true);
            acceptor.start();

            CountDownLatch jsonLatch = new CountDownLatch(1);
            AtomicReference<JSONObject> jsonResp = new AtomicReference<>();
            TcpClient.sendRequest("GET_SPECIALTIES", new JSONObject(), new TcpClient.ResponseCallback() {
                @Override public void onSuccess(JSONObject response) {
                    jsonResp.set(response);
                    jsonLatch.countDown();
                }
                @Override public void onError(String message) {
                    jsonLatch.countDown();
                }
            });
            assertTrue(jsonLatch.await(5, TimeUnit.SECONDS));
            assertNotNull(jsonResp.get());
            assertEquals("GET_SPECIALTIES", jsonResp.get().optString("echoAction"));

            File tempDir = Files.createTempDirectory("clinic-tcp-test").toFile();
            CountDownLatch fileLatch = new CountDownLatch(1);
            AtomicReference<File> downloaded = new AtomicReference<>();
            TcpClient.downloadFile("DOWNLOAD_REPORT_FILE", new JSONObject(), tempDir, new TcpClient.FileCallback() {
                @Override public void onSuccess(File file) {
                    downloaded.set(file);
                    fileLatch.countDown();
                }
                @Override public void onError(String message) {
                    fileLatch.countDown();
                }
            });
            assertTrue(fileLatch.await(5, TimeUnit.SECONDS));
            assertNotNull(downloaded.get());
            assertTrue(Files.readString(downloaded.get().toPath(), StandardCharsets.UTF_8).contains("Bao cao phong kham"));
            TcpClient.setSessionToken("");
        }
    }
}
