// src/main/java/com/smart/attendance/dto/LocationHeartbeatRequest.java
package com.smart.attendance.dto;

public class LocationHeartbeatRequest {

    private Long   sessionId;
    private Long   studentId;
    private Double latitude;
    private Double longitude;
    /** GPS accuracy from navigator.geolocation in metres — optional. */
    private Double accuracyMeters;
    /** True if the student intentionally disabled GPS. */
    private Boolean gpsDisabled;

    public Long   getSessionId()                   { return sessionId; }
    public void   setSessionId(Long v)             { this.sessionId = v; }

    public Long   getStudentId()                   { return studentId; }
    public void   setStudentId(Long v)             { this.studentId = v; }

    public Double getLatitude()                    { return latitude; }
    public void   setLatitude(Double v)            { this.latitude = v; }

    public Double getLongitude()                   { return longitude; }
    public void   setLongitude(Double v)           { this.longitude = v; }

    public Double getAccuracyMeters()              { return accuracyMeters; }
    public void   setAccuracyMeters(Double v)      { this.accuracyMeters = v; }

    public Boolean getGpsDisabled()                { return gpsDisabled; }
    public void    setGpsDisabled(Boolean v)       { this.gpsDisabled = v; }
}