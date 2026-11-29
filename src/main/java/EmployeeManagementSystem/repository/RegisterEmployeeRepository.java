package EmployeeManagementSystem.repository;

import EmployeeManagementSystem.entity.RegisterEmployee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RegisterEmployeeRepository
        extends JpaRepository<RegisterEmployee, Long> {

    RegisterEmployee findByUserId(String userId);
    RegisterEmployee findByUserIdIgnoreCase(String userId);
    Optional<RegisterEmployee> findFirstByUserIdIsNotNullOrderByIdDesc();

    Optional<RegisterEmployee> findFirstByOrderByIdDesc();

    Optional<RegisterEmployee> findByEmail(String email);
    Optional<RegisterEmployee> findByEmailIgnoreCase(String email);

    @Query("""
            SELECT r
            FROM RegisterEmployee r
            JOIN r.employee e
            WHERE e.dateOfBirth IS NOT NULL
              AND (
                (:wrapsYear = false AND
                  (MONTH(e.dateOfBirth) * 100 + DAY(e.dateOfBirth)) BETWEEN :startMonthDay AND :endMonthDay)
                OR
                (:wrapsYear = true AND
                  ((MONTH(e.dateOfBirth) * 100 + DAY(e.dateOfBirth)) >= :startMonthDay
                   OR (MONTH(e.dateOfBirth) * 100 + DAY(e.dateOfBirth)) <= :endMonthDay))
              )
            ORDER BY
              CASE WHEN (MONTH(e.dateOfBirth) * 100 + DAY(e.dateOfBirth)) >= :startMonthDay
                   THEN 0 ELSE 1 END,
              MONTH(e.dateOfBirth),
              DAY(e.dateOfBirth)
            """)
    List<RegisterEmployee> findUpcomingBirthdays(
            @Param("startMonthDay") int startMonthDay,
            @Param("endMonthDay") int endMonthDay,
            @Param("wrapsYear") boolean wrapsYear);

    // ============================================================
    // REPORTING MANAGERS
    // ============================================================

    @Query("""
    SELECT r
    FROM RegisterEmployee r
    WHERE r.departmentId = (
        SELECT d.id
        FROM Department d
        WHERE LOWER(d.departmentName) = LOWER(:department)
    )
    AND LOWER(r.designation) IN (
        'manager',
        'senior manager',
        'team lead',
        'project manager'
    )
    ORDER BY r.name ASC
""")
    List<RegisterEmployee> findReportingManagers(
            @Param("department") String department
    );
}