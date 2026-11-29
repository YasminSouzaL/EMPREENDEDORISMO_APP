package com.ex.grupoempr.empreendedorismo.ai;

import com.ex.grupoempr.empreendedorismo.learning.DocumentService;
import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class TeachingFeedbackControllerTest {
    @Test void teacherReceivesNamesButProviderOnlySeesPseudonymsAndIdenticalEvidenceIsCached() {
        var auth=mock(PortalAuthService.class);var db=mock(JdbcTemplate.class);var docs=mock(DocumentService.class);var gemini=mock(GeminiService.class);
        var teacher=new PortalAuthService.Actor("teacher-private-id","school-private-id","Marina","private@example.invalid","teacher",List.of("matematica"),List.of());
        when(auth.require("token")).thenReturn(teacher);
        Map<String,Object> result=Map.of("id","private-attempt-id","studentId",731L,"courseId","matematica","classId","matematica-3-a","content","Frações","skill","Comparar","correctAnswers",0,"totalQuestions",1);
        when(docs.read(teacher,"learning")).thenReturn(Map.of("results",List.of(result)));
        when(db.queryForList("select id,payload,completed_at from portal_extra where school_id=? and course_id=? and class_id=?","school-private-id","matematica","matematica-3-a")).thenReturn(List.of());
        when(db.queryForList("select id,nome from aluno where school_id=? and turma=? order by nome","school-private-id","8º ano A")).thenReturn(List.of(Map.of("id",731L,"nome","Nome particular")));
        when(gemini.generate(anyString(),anyString(),anyString(),anyString())).thenReturn(new GeminiService.Reply("Revisar o raciocínio do Estudante 1.","gemini","ok"));
        var controller=new TeachingFeedbackController(auth,docs,db,gemini);var input=Map.<String,Object>of("courseId","matematica","classId","matematica-3-a");
        var first=controller.generate("token",input);var second=controller.generate("token",input);
        assertEquals("gemini",first.get("provider"));assertEquals(first.get("analysis"),second.get("analysis"));assertEquals(1,first.get("total"));assertTrue(first.get("students").toString().contains("Nome particular"));
        var prompt=ArgumentCaptor.forClass(String.class);verify(gemini,times(1)).generate(anyString(),anyString(),prompt.capture(),anyString());
        for(String value:List.of("Nome particular","private@example.invalid","731","private-attempt-id","school-private-id")) assertFalse(prompt.getValue().contains(value));assertTrue(prompt.getValue().contains("Estudante 1"));
        verify(auth,times(2)).authorizeClass(teacher,"matematica","matematica-3-a");
    }
    @Test void studentsAndTeachersOutsideTheirScopeCannotReadFeedback() {
        var auth=mock(PortalAuthService.class);var db=mock(JdbcTemplate.class);var docs=mock(DocumentService.class);var gemini=mock(GeminiService.class);var controller=new TeachingFeedbackController(auth,docs,db,gemini);
        when(auth.require("student")).thenReturn(new PortalAuthService.Actor("s","school","Luna","s@example.invalid","student",List.of(),List.of()));
        assertEquals(403,assertThrows(ResponseStatusException.class,()->controller.local("student","matematica","matematica-3-a",null)).getStatusCode().value());
        var teacher=new PortalAuthService.Actor("t","school","Teacher","t@example.invalid","teacher",List.of("portugues"),List.of());when(auth.require("teacher")).thenReturn(teacher);doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(auth).authorizeClass(teacher,"matematica","matematica-3-a");
        assertEquals(403,assertThrows(ResponseStatusException.class,()->controller.local("teacher","matematica","matematica-3-a",null)).getStatusCode().value());verifyNoInteractions(db,docs,gemini);
    }
}
