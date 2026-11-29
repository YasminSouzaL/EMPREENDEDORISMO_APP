package com.ex.grupoempr.empreendedorismo.learning;

import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import static com.ex.grupoempr.empreendedorismo.learning.DocumentService.*;

@RestController
public class StudentRankingController {
    private final PortalAuthService auth;private final GroupService groups;
    public StudentRankingController(PortalAuthService auth,GroupService groups) {this.auth=auth;this.groups=groups;}
    public static double studentGrade(List<Map<String,Object>> results,long student,String course,String classId) {
        double correct=0,total=0;for(var result:results) if(asId(result.get("studentId"))==student && course.equals(string(result,"courseId")) && classId.equals(string(result,"classId"))) {correct+=((Number)result.get("correctAnswers")).doubleValue();total+=((Number)result.get("totalQuestions")).doubleValue();}return total==0?0:10*correct/total;
    }
    @GetMapping("/student/groups") public List<Map<String,Object>> groups(@RequestHeader(value="Authorization",required=false) String token) {return groups.list(auth.require(token));}
    @PostMapping("/student/groups") public Map<String,Object> create(@RequestHeader(value="Authorization",required=false) String token,@RequestBody Map<String,Object> input) {return groups.create(auth.require(token),input);}
    @PatchMapping("/student/groups/{id}") public Map<String,Object> rename(@RequestHeader(value="Authorization",required=false) String token,@PathVariable String id,@RequestBody Map<String,Object> input) {return groups.rename(auth.require(token),id,string(input,"name"));}
    @PostMapping("/student/groups/{id}/join") public Map<String,Object> join(@RequestHeader(value="Authorization",required=false) String token,@PathVariable String id) {return groups.join(auth.require(token),id);}
    @PostMapping("/student/groups/{id}/leave") public Map<String,Object> leave(@RequestHeader(value="Authorization",required=false) String token,@PathVariable String id) {return groups.leave(auth.require(token),id);}
    @GetMapping("/student/ranking") public Map<String,Object> ranking(@RequestHeader(value="Authorization",required=false) String token) {return groups.ranking(auth.require(token));}
    @GetMapping("/student/group-policy") public Map<String,Object> studentPolicy(@RequestHeader(value="Authorization",required=false) String token,@RequestParam String courseId,@RequestParam String classId) {var actor=auth.require(token);groups.requireScope(actor,courseId,classId);return groups.policy(actor.schoolId(),courseId,classId);}
    @GetMapping("/teaching/group-policy") public Map<String,Object> teachingPolicy(@RequestHeader(value="Authorization",required=false) String token,@RequestParam String courseId,@RequestParam String classId) {var actor=auth.require(token);requireTeacher(actor);auth.authorizeClass(actor,courseId,classId);return groups.policy(actor.schoolId(),courseId,classId);}
    @PatchMapping("/teaching/group-policy") public Map<String,Object> savePolicy(@RequestHeader(value="Authorization",required=false) String token,@RequestBody Map<String,Object> input) {return groups.savePolicy(auth.require(token),input);}
}
