package com.student.management.students.api;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentConcurrencyApiTest extends StudentApiTestBase {
    @Test
    void reusedWorkersNeverMixTenantsAndOnlyOneEditorCanWin() throws Exception {
        String other = "/api/v1/" + schoolB.slug() + "/students";
        long a = add(registrar, schoolA.slug(), "Anya");
        long b = add(registrarB, schoolB.slug(), "Bina");
        try (var pool = Executors.newFixedThreadPool(4)) {
            var start = new CyclicBarrier(4);
            Callable<Void> reader = () -> {
                start.await(10, TimeUnit.SECONDS);
                for (int i = 0; i < 4; i++) {
                    getJson(registrar, base).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                            .andExpect(jsonPath("$.content[0].id").value((int) a));
                    getJson(registrarB, other).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                            .andExpect(jsonPath("$.content[0].id").value((int) b));
                    getJson(registrarB, base).andExpect(status().isNotFound());
                    getJson(registrar, base + "/" + b + "/sections/parents").andExpect(status().isNotFound());
                }
                return null;
            };
            var one = pool.submit(reader);
            var two = pool.submit(reader);
            String url = base + "/" + a + "/sections/address";
            Callable<Integer> edit = () -> {
                start.await(10, TimeUnit.SECONDS);
                return putJson(registrar, url, "{\"version\":1,\"data\":{\"currentCity\":\"Patna\"}}")
                        .andReturn().getResponse().getStatus();
            };
            var first = pool.submit(edit);
            var second = pool.submit(edit);
            assertEquals(List.of(200, 409), List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS))
                    .stream().sorted().toList());
            one.get(20, TimeUnit.SECONDS);
            two.get(20, TimeUnit.SECONDS);
        }
        getJson(registrar, base + "/" + a + "/history").andExpect(jsonPath("$.totalElements").value(1));
        getJson(registrarB, other + "/" + b + "/history").andExpect(jsonPath("$.totalElements").value(0));
    }

    private long add(String token, String slug, String first) throws Exception {
        return createStudent(token, slug, studentBody(first, "Singh", "2015-01-01", "9888888888",
                standardId(token, slug, "Class 5"), "A-1", null));
    }
}
