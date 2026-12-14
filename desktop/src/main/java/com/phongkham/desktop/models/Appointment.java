package com.phongkham.desktop.models;

import java.io.Serializable;

public class Appointment implements Serializable {
    public static final String STATUS_BOOKED = "BOOKED";
    public static final String STATUS_ARRIVED = "ARRIVED";
    public static final String STATUS_CONFIRMED = STATUS_ARRIVED;
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_NO_SHOW = "NO_SHOW";
    public static final String STATUS_NOSHOW = STATUS_NO_SHOW;
    public static final String STATUS_REFERRED = "REFERRED";

    private int id;
    private String appointmentCode;
    private int patientId;
    private String patientName;
    private String patientPhone;
    private int doctorId;
    private String doctorName;
    private String specialtyName;
    private String appointmentDate;
    private String timeSlot;
    private String roomCode;
    private String symptoms;
    private String status;
    private String appointmentType;
    private int queueNumber;
    private int callCount;
    private String arrivalTime;
    private String cancelReason;
    private double fee;
    private boolean isPaid;
    private String createdAt;

    public Appointment() {
        this.status = STATUS_BOOKED;
        this.appointmentType = "Khám theo hẹn";
        this.queueNumber = 0;
        this.callCount = 0;
        this.roomCode = "P101";
        this.isPaid = false;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getAppointmentCode() { return appointmentCode; }
    public void setAppointmentCode(String appointmentCode) { this.appointmentCode = appointmentCode; }

    public int getPatientId() { return patientId; }
    public void setPatientId(int patientId) { this.patientId = patientId; }

    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }

    public String getPatientPhone() { return patientPhone; }
    public void setPatientPhone(String patientPhone) { this.patientPhone = patientPhone; }

    public int getDoctorId() { return doctorId; }
    public void setDoctorId(int doctorId) { this.doctorId = doctorId; }

    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }

    public String getSpecialtyName() { return specialtyName; }
    public void setSpecialtyName(String specialtyName) { this.specialtyName = specialtyName; }

    public String getAppointmentDate() { return appointmentDate; }
    public void setAppointmentDate(String appointmentDate) { this.appointmentDate = appointmentDate; }

    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }

    public String getRoomCode() { return roomCode != null ? roomCode : "P101"; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }

    public String getSymptoms() { return symptoms; }
    public void setSymptoms(String symptoms) { this.symptoms = symptoms; }

    public String getStatus() {
        if ("CONFIRMED".equals(status)) return queueNumber > 0 ? STATUS_ARRIVED : STATUS_BOOKED;
        if ("PENDING".equals(status)) return STATUS_BOOKED;
        if ("WAITING".equals(status) || "CALLED".equals(status)) return STATUS_ARRIVED;
        if ("EXAMINING".equals(status)) return STATUS_IN_PROGRESS;
        if ("NOSHOW".equals(status)) return STATUS_NO_SHOW;
        return status;
    }
    public void setStatus(String status) { this.status = status; }

    public String getAppointmentType() { return appointmentType != null ? appointmentType : "Khám theo hẹn"; }
    public void setAppointmentType(String appointmentType) { this.appointmentType = appointmentType; }

    public int getQueueNumber() { return queueNumber; }
    public void setQueueNumber(int queueNumber) { this.queueNumber = queueNumber; }

    public int getCallCount() { return callCount; }
    public void setCallCount(int callCount) { this.callCount = callCount; }

    public String getArrivalTime() { return arrivalTime; }
    public void setArrivalTime(String arrivalTime) { this.arrivalTime = arrivalTime; }

    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }

    public double getFee() { return fee; }
    public void setFee(double fee) { this.fee = fee; }

    public boolean isPaid() { return isPaid; }
    public void setPaid(boolean paid) { isPaid = paid; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
