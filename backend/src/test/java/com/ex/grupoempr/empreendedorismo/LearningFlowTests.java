package com.ex.grupoempr.empreendedorismo;

import com.ex.grupoempr.empreendedorismo.learning.*;
import com.ex.grupoempr.empreendedorismo.portal.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ex.grupoempr.empreendedorismo.learning.DocumentService.*;

@SpringBootTest(properties={"enigma.demo.enabled=true","enigma.demo.password=fixture-password-123"})
class LearningFlowTests {
    @Autowired PortalController portal;
    @Autowired PortalAuthService auth;
    @Autowired TeachingController teaching;
    @Autowired ExtraService extras;
    @Autowired StudentRankingController ranking;
    @Autowired DocumentService documents;
    @Autowired QuestionBankController questionBank;
    @Autowired JdbcTemplate db;
    @Autowired WebApplicationContext webContext;
    @Autowired GroupService groups;
    String login(String email) {return "Bearer "+portal.login(new PortalController.Login(email,"fixture-password-123")).get("accessToken");}
    @Test void publishedWorkFeedsEvidenceAndGroupAverageWithoutLeakingOtherGroups() {
        String teacher=login("professor@demo.enigma"),student=login("aluno@demo.enigma");var actor=auth.require(student);
        assertTrue(teaching.courses(student).stream().anyMatch(c->c.get("id").equals("matematica") && !items(c,"contents").isEmpty()));
        var content=teaching.createContent(teacher,Map.of("courseId","matematica","classId","matematica-3-a","title","Revisão","body","Compare as partes de um inteiro.","url",""));
        assertEquals("Revisão atualizada",teaching.editContent(teacher,string(content,"id"),Map.of("title","Revisão atualizada")).get("title"));
        teaching.deleteContent(teacher,string(content,"id"));
        var assigned=teaching.publish(teacher,Map.of("title","Simulado de revisão","type","simulation","courseId","matematica","classId","matematica-3-a","questionIds",List.of("demo-fraction","demo-percent","demo-multiply")));
        assertEquals(3,assigned.size());String id=string(assigned.stream().filter(a->auth.studentIds(actor).contains(asId(a.get("studentId")))).findFirst().orElseThrow(),"id");assertEquals(1,assigned.stream().map(a->a.get("assessmentId")).distinct().count());assertTrue(assigned.stream().allMatch(a->a.get("questionIds").equals(List.of("demo-fraction","demo-percent","demo-multiply")))) ;int before=items(documents.read(auth.require(teacher),"learning"),"results").size();
        for(String question:List.of("demo-fraction","demo-percent","demo-multiply")) {var safe=extras.start(actor,id,question);assertFalse(safe.containsKey("correctOptionId"));extras.answer(actor,id,question,question.equals("demo-fraction")?"a":"b");}
        var results=items(documents.read(auth.require(teacher),"learning"),"results");assertEquals(before+3,results.size());assertEquals(3,results.stream().filter(r->id.equals(r.get("assignmentId"))).count());assertTrue(results.stream().filter(r->id.equals(r.get("assignmentId"))).allMatch(r->r.containsKey("questionId") && r.containsKey("skill") && r.containsKey("content") && !Boolean.TRUE.equals(r.get("extra"))));
        assertEquals(3,extras.attempts(actor,id).size());assertThrows(ResponseStatusException.class,()->extras.answer(actor,id,"demo-fraction","a"));
        var own=ranking.groups(student).stream().filter(g->"demo-stars".equals(g.get("id"))).findFirst().orElseThrow();assertFalse(own.containsKey("average"));assertFalse(own.containsKey("studentIds"));assertTrue(own.containsKey("league"));
        assertEquals("Equipe da Luna",ranking.rename(student,"demo-stars",Map.of("name","Equipe da Luna")).get("name"));assertThrows(ResponseStatusException.class,()->ranking.rename(student,"demo-rockets",Map.of("name","Intrusão")));
        var learning=documents.read(auth.require(teacher),"learning");learning.put("results",new ArrayList<>());assertThrows(ResponseStatusException.class,()->documents.save(auth.require(teacher),"learning",learning));
        assertThrows(ResponseStatusException.class,()->teaching.createContent(student,Map.of("courseId","matematica","classId","matematica-3-a","title","Não permitido","body","Texto")));
    }
    @Test void groupGradeUsesEveryAnswerAndStudentsWithNoAnswersScoreZero() {
        List<Map<String,Object>> results=List.of(Map.of("studentId",1,"courseId","matematica","classId","matematica-3-a","correctAnswers",1,"totalQuestions",1),Map.of("studentId",1,"courseId","matematica","classId","matematica-3-a","correctAnswers",0,"totalQuestions",1),Map.of("studentId",1,"courseId","portugues","classId","portugues-3-a","correctAnswers",1,"totalQuestions",1));
        assertEquals(5,StudentRankingController.studentGrade(results,1,"matematica","matematica-3-a"));assertEquals(0,StudentRankingController.studentGrade(results,2,"matematica","matematica-3-a"));
        assertTrue(matchesClass("8º ano A","matematica-3-a"));assertFalse(matchesClass("7º ano A","matematica-3-a"));
    }
    @Test void questionBankRestoresMissingRowsAndCanRunAgainWithoutDuplicating() throws Exception {
        var sample=db.queryForMap("select id,payload from public_question order by id limit 1");
        assertEquals(500,db.queryForObject("select count(*) from public_question",Integer.class));
        db.update("delete from public_question where id=?",sample.get("id"));
        questionBank.run();
        assertEquals(500,db.queryForObject("select count(*) from public_question",Integer.class));
        assertEquals(sample.get("payload"),db.queryForObject("select payload from public_question where id=?",String.class,sample.get("id")));
        questionBank.run();
        assertEquals(500,db.queryForObject("select count(*) from public_question",Integer.class));
    }
    @Test void browserCanDeleteFromConfiguredOriginOnly() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(webContext).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/teaching/contents/example")
                .header("Origin","http://localhost:5173").header("Access-Control-Request-Method","DELETE")
                .header("Access-Control-Request-Headers","authorization"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Access-Control-Allow-Origin","http://localhost:5173"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Access-Control-Allow-Methods",org.hamcrest.Matchers.containsString("DELETE")));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/teaching/contents/example")
                .header("Origin","https://untrusted.example").header("Access-Control-Request-Method","DELETE"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
    }
    @Test void databaseKeepaliveReadsTheStudentTableWithoutChangingRows() {
        Integer before=db.queryForObject("select count(*) from aluno",Integer.class);
        assertDoesNotThrow(extras::keepDatabaseAlive);
        assertEquals(before,db.queryForObject("select count(*) from aluno",Integer.class));
    }
    private PortalAuthService.Actor peer(String name) {
        String school="00000000-0000-0000-0000-000000000001",id=UUID.randomUUID().toString();
        long student=db.queryForObject("select id from aluno where school_id=? and nome=?",Long.class,school,name);
        db.update("insert into portal_member(id,school_id,name,email,role,password_hash,course_ids,class_ids) values(?,?,?,?,?,?,?,?)",id,school,name,id+"@fixture.test","student","unused","","");
        db.update("insert into portal_member_student(member_id,student_id) values(?,?)",id,student);
        return new PortalAuthService.Actor(id,school,name,id+"@fixture.test","student",List.of(),List.of());
    }
    @Test void studentsChooseGroupsWithAtomicCapacityAndPrivateRanking() throws Exception {
        var luna=auth.require(login("aluno@demo.enigma"));var pedro=peer("Pedro Santos");var sofia=peer("Sofia Costa");var teacher=auth.require(login("professor@demo.enigma"));
        // A professora precisa de vínculo explícito para esta disciplina de teste.
        teacher=new PortalAuthService.Actor(teacher.id(),teacher.schoolId(),teacher.name(),teacher.email(),"teacher",List.of("historia"),List.of());
        groups.savePolicy(teacher,Map.of("courseId","historia","classId","historia-3-a","capacity",2));
        var first=groups.create(luna,Map.of("courseId","historia","classId","historia-3-a","name","Time Explorador"));String id=string(first,"id");assertEquals("forming",first.get("status"));
        assertThrows(ResponseStatusException.class,()->groups.create(luna,Map.of("courseId","historia","classId","historia-3-a","name","Duplicado")));
        var gate=new java.util.concurrent.CountDownLatch(1);var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var attempts=List.of(pedro,sofia).stream().map(actor->pool.submit(()->{gate.await();try {groups.join(actor,id);return true;}catch(ResponseStatusException error) {assertEquals(409,error.getStatusCode().value());return false;}})).toList();
            gate.countDown();int admitted=0;for(var result:attempts) if(result.get(20,java.util.concurrent.TimeUnit.SECONDS)) admitted++;assertEquals(1,admitted);
        } finally {pool.shutdownNow();}
        var own=groups.list(luna).stream().filter(g->id.equals(g.get("id"))).findFirst().orElseThrow();assertEquals(2,own.get("memberCount"));assertEquals("active",own.get("status"));
        String json=tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(groups.ranking(luna));
        for(String hidden:List.of("studentIds","studentGrades","average","results","elapsedSeconds")) assertFalse(json.contains("\""+hidden+"\""),hidden);
        assertThrows(ResponseStatusException.class,()->groups.create(luna,Map.of("courseId","historia","classId","historia-2-a","name","Outra turma")));
        groups.leave(luna,id);assertEquals("forming",groups.list(luna).stream().filter(g->id.equals(g.get("id"))).findFirst().orElseThrow().get("status"));
    }
    @Test void legacyAccountsKeepAccessWithHashedPortalPasswordAndSharedSchool() {
        String suffix=UUID.randomUUID().toString(),teacherEmail="teacher-"+suffix+"@legacy.test",studentEmail="student-"+suffix+"@legacy.test",password="legacy-fixture-password";
        db.update("insert into escola(nome) values(?)","Escola histórica "+suffix);long legacySchool=db.queryForObject("select id from escola where nome=?",Long.class,"Escola histórica "+suffix);
        db.update("insert into professor(nome,email,senha,escola_id) values(?,?,?,?)","Professor histórico",teacherEmail,password,legacySchool);
        db.update("insert into aluno(nome,matricula,turma,email,senha,escola_id) values(?,?,?,?,?,?)","Aluno histórico","HIST-"+suffix,"8º ano A",studentEmail,password,legacySchool);
        String teacherToken="Bearer "+portal.login(new PortalController.Login(teacherEmail,password)).get("accessToken");var teacher=auth.require(teacherToken);assertEquals("teacher",teacher.role());
        String school=teacher.schoolId();assertEquals(school,db.queryForObject("select school_id from aluno where email=?",String.class,studentEmail));
        String hash=db.queryForObject("select password_hash from portal_member where email=?",String.class,teacherEmail);assertNotEquals(password,hash);assertTrue(PasswordHasher.matches(password,hash));
        assertEquals(password,db.queryForObject("select senha from professor where email=?",String.class,teacherEmail));
        String studentToken="Bearer "+portal.login(new PortalController.Login(studentEmail,password)).get("accessToken");var student=auth.require(studentToken);assertEquals("student",student.role());assertEquals(school,student.schoolId());assertEquals(1,auth.studentIds(student).size());
        portal.login(new PortalController.Login(teacherEmail,password));assertEquals(1,db.queryForObject("select count(*) from portal_member where email=?",Integer.class,teacherEmail));
    }
}
