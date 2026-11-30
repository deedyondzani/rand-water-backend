package randwater.quality.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import randwater.quality.entity.AuditLog;
import randwater.quality.repository.AuditLogRepository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public List<AuditLog> getAll() {
        return auditLogRepository.findTop100ByOrderByEventTimestampDesc();
    }

    public Page<AuditLog> getFiltered(String plant, String username, String eventType,
                                      LocalDateTime fromTs, LocalDateTime toTs,
                                      List<String> excludeTypes,
                                      int page, int size) {
        String excludeCsv = (excludeTypes == null || excludeTypes.isEmpty())
            ? null
            : String.join(",", excludeTypes);
        Pageable pageable = PageRequest.of(page, size);
        return auditLogRepository.findWithFilters(plant, username, eventType,
            fromTs, toTs, excludeCsv, pageable);
    }

    public AuditLog log(String username, String plantName, String eventType,
                        String details, String ipAddress) {
        AuditLog entry = new AuditLog();
        entry.setUsername(username);
        entry.setPlantName(plantName);
        entry.setEventType(eventType);
        entry.setDetails(details);
        entry.setIpAddress(ipAddress);
        return auditLogRepository.save(entry);
    }

    public AuditLog addNote(Integer logId, String note, String username) {
        return auditLogRepository.findById(logId).map(entry -> {
            entry.setNote(note);
            entry.setNoteBy(username);
            entry.setNoteAt(LocalDateTime.now());
            return auditLogRepository.save(entry);
        }).orElse(null);
    }

    // Distinct dates that have entries (last 30 days), newest first
    public List<String> getAvailableDates() {
        return auditLogRepository.findAllByOrderByEventTimestampDesc().stream()
            .filter(a -> a.getEventTimestamp() != null)
            .map(a -> a.getEventTimestamp().toLocalDate().toString())
            .distinct()
            .sorted(java.util.Comparator.reverseOrder())
            .limit(30)
            .collect(java.util.stream.Collectors.toList());
    }


    /**
     * Returns the authenticated username from the JWT security context.
     * Falls back to "system" for scheduled tasks / async threads.
     */
    public static String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()
                || auth instanceof AnonymousAuthenticationToken) {
            return "system";
        }
        return auth.getName();
    }
}
