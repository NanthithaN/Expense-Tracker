package com.expensetracker.service;

import com.expensetracker.dto.RuleDtos.RuleRequest;
import com.expensetracker.dto.RuleDtos.RuleTestRequest;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Role;
import com.expensetracker.entity.Rule;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.repository.RuleRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.strategy.CategorizationResult;
import com.expensetracker.strategy.CategorizationStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RuleServiceTest {

    @Mock private RuleRepository ruleRepository;
    @Mock private CategoryService categoryService;
    @Mock private UserRepository userRepository;
    @Mock private CategorizationStrategy strategy;
    @InjectMocks private RuleService service;

    @Test
    void enforcesOneRulePerCategoryAndTestsSubThenMain() {
        User u = new User("Admin", "a@t.com", "pw", Role.ADMIN);
        Category main = new Category(u, "Food", "#111111");
        ReflectionTestUtils.setField(main, "id", 10L);
        Category sub = new Category(u, "Lunch", "#222222");
        sub.setParent(main);
        ReflectionTestUtils.setField(sub, "id", 11L);

        when(categoryService.getOwnedCategory(1L, 11L)).thenReturn(sub);
        when(ruleRepository.existsByCategoryId(11L)).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.create(1L, new RuleRequest("lunch", 11L, true)));

        Rule subRule = new Rule(u, "lunch", sub, true);
        ReflectionTestUtils.setField(subRule, "id", 5L);
        when(ruleRepository.findAllActiveWithCategory()).thenReturn(List.of(subRule));
        when(strategy.match("team lunch", List.of(subRule))).thenReturn(CategorizationResult.matched(subRule));

        var res = service.testRule(1L, new RuleTestRequest("team lunch", null));
        assertTrue(res.matched());
        assertEquals("Lunch", res.categoryName());

        var direct = service.testRule(1L, new RuleTestRequest("uber ride", "uber"));
        assertTrue(direct.matched());
        assertEquals("uber", direct.matchedKeyword());
    }
}
