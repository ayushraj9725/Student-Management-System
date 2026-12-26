package com.student.management.students.api;

import jakarta.persistence.EntityManagerFactory;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Slf4j
class StudentQueryBudgetApiTest extends StudentApiTestBase {
    @Autowired EntityManagerFactory factory;

    @Test
    void pageSizeDoesNotMultiplyQueriesAndAddressSaveHasBoundedWork() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        Long id = createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", cls, null, null));
        jdbc.update("""
                INSERT INTO sd_student(organization_id, student_code, standard_id, first_name, last_name, full_name,
                  single_name, date_of_birth, gender, status, completion_percent, ready_for_registration, medical_alert, version, created_at)
                SELECT ?, 'TEST-' || x, ?, 'Sample', 'Rai', 'Sample Rai', false, DATE '2015-01-01', 'MALE',
                  'ACTIVE', 0, false, false, 0, CURRENT_TIMESTAMP FROM SYSTEM_RANGE(1, 50000)
                """, schoolA.id(), cls);
        String profile = base + "/" + id;
        getJson(registrar, profile + "/completion").andExpect(status().isOk());
        Statistics stats = factory.unwrap(SessionFactory.class).getStatistics();
        boolean enabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            long small = searchStatements(stats, 1);
            long large = searchStatements(stats, 100);
            assertEquals(small, large);
            assertTrue(small >= 3);
            long before = stats.getPrepareStatementCount();
            getJson(registrar, profile + "/completion").andExpect(status().isOk());
            long read = stats.getPrepareStatementCount() - before;
            before = stats.getPrepareStatementCount();
            putJson(registrar, profile + "/sections/address", "{\"version\":1,\"data\":{\"currentCity\":\"Patna\"}}")
                    .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
            long save = stats.getPrepareStatementCount() - before;
            log.info("operation=student_query_budget searchOne={} searchHundred={} completion={} addressSave={}",
                    small, large, read, save);
            // Same filter chain and two base reads, plus four lookups, two section scores, student, address and audit.
            assertTrue(save <= read + 9, "Unexpected extra queries on section save: " + save);
        } finally {
            stats.setStatisticsEnabled(enabled);
        }
    }

    private long searchStatements(Statistics stats, int size) throws Exception {
        long before = stats.getPrepareStatementCount();
        getJson(registrar, base + "?q=samp&size=" + size).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(50000)).andExpect(jsonPath("$.content.length()").value(size))
                .andExpect(jsonPath("$.content[0].standardName").value("Class 5"));
        return stats.getPrepareStatementCount() - before;
    }
}
