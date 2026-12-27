
package com.expensetracker.controller;

import com.expensetracker.dto.RuleDtos.RuleRequest;
import com.expensetracker.dto.RuleDtos.RuleTestRequest;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.User;
import com.expensetracker.security.CustomUserDetails;
import com.expensetracker.service.RuleService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RuleControllerTest {

    @Mock
    private RuleService ruleService;

    @InjectMocks
    private RuleController controller;

    private CustomUserDetails principal() {

        User user = new User("Test", "test@gmail.com", "password", Role.USER);

        ReflectionTestUtils.setField(user, "id", 1L);

        return new CustomUserDetails(user);
    }

    @Test
    void testListRules() {

        when(ruleService.list(1L)).thenReturn(List.of());

        var response = controller.list(principal());

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(ruleService).list(1L);
    }

    @Test
    void testCreateRule() {

        RuleRequest request = new RuleRequest("lunch", 1L, true);

        var response = controller.create(principal(), request);

        assertEquals(201, response.getStatusCode().value());

        verify(ruleService).create(1L, request);
    }

    @Test
    void testUpdateRule() {

        RuleRequest request = new RuleRequest("lunch", 1L, true);

        var response = controller.update(principal(), 10L, request);

        assertEquals(200, response.getStatusCode().value());

        verify(ruleService).update(1L, 10L, request);
    }

    @Test
    void testDeleteRule() {

        var response = controller.delete(principal(), 10L);

        assertEquals(204, response.getStatusCode().value());
        assertNull(response.getBody());

        verify(ruleService).delete(1L, 10L);
    }

    @Test
    void testRuleMatching() {

        RuleTestRequest request =
                new RuleTestRequest("lunch", null);

        var response = controller.testRule(principal(), request);

        assertEquals(200, response.getStatusCode().value());

        verify(ruleService).testRule(1L, request);
    }

    @Test
    void testRuleServiceException() {

        when(ruleService.list(1L))
                .thenThrow(new RuntimeException("Unable to load rules"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> controller.list(principal())
        );

        assertEquals("Unable to load rules", exception.getMessage());
    }
}
