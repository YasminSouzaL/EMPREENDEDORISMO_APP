package com.ex.grupoempr.empreendedorismo.learning;

import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService;
import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService.Actor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import static com.ex.grupoempr.empreendedorismo.learning.DocumentService.*;

@Service
public class GroupService {
    private final JdbcTemplate db;private final PortalAuthService auth;private final DocumentService documents;
    private final JsonMapper mapper=JsonMapper.builder().build();
    public GroupService(JdbcTemplate db,PortalAuthService auth,DocumentService documents) {this.db=db;this.auth=auth;this.documents=documents;}
    public long studentId(Actor actor) {if(!actor.role().equals("student")) throw new ResponseStatusException(HttpStatus.FORBIDDEN);var ids=auth.studentIds(actor);if(ids.size()!=1) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Perfil sem vínculo único de aluno.");return ids.get(0);}
    public void requireScope(Actor actor,String course,String classId) {
        long id=studentId(actor);if(!TeachingController.COURSES.containsKey(course)) bad("Disciplina inválida.");
        var labels=db.queryForList("select turma from aluno where id=? and school_id=?",String.class,id,actor.schoolId());
        if(!classId.startsWith(course+"-") || labels.stream().noneMatch(label->matchesClass(label,classId))) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Turma fora do seu perfil.");
    }
    public Map<String,Object> policy(String school,String course,String classId) {var rows=db.queryForList("select capacity from portal_group_policy where school_id=? and course_id=? and class_id=?",Integer.class,school,course,classId);return Map.of("courseId",course,"classId",classId,"capacity",rows.isEmpty()?6:rows.get(0),"minimumMembers",2);}
    private void lock(String school) {db.queryForObject("select id from portal_school where id=? for update",String.class,school);}
    private void store(String school,Map<String,Object> data) {String payload=mapper.writeValueAsString(data);if(((Number)data.get("revision")).longValue()==0) db.update("insert into portal_documents(school_id,domain,revision,payload) values(?,'gamification',1,?)",school,payload);else db.update("update portal_documents set revision=revision+1,payload=? where school_id=? and domain='gamification'",payload,school);}
    @Transactional public Map<String,Object> savePolicy(Actor actor,Map<String,Object> input) {
        requireTeacher(actor);String course=string(input,"courseId"),classId=string(input,"classId");auth.authorizeClass(actor,course,classId);
        if(!TeachingController.COURSES.containsKey(course) || classId.isBlank()) bad("Disciplina ou turma inválida.");
        if(!(input.get("capacity") instanceof Number n) || n.doubleValue()!=n.intValue() || n.intValue()<2 || n.intValue()>100) bad("A capacidade deve ser um inteiro de 2 a 100.");
        int capacity=((Number)input.get("capacity")).intValue();lock(actor.schoolId());var data=documents.full(actor.schoolId(),"gamification");
        for(var group:items(data,"groups")) if(course.equals(string(group,"courseId")) && classId.equals(string(group,"classId"))) {if(GamificationValidator.ids(group).size()>capacity) bad("A capacidade é menor que um grupo existente.");group.put("capacity",capacity);}
        if(db.update("update portal_group_policy set capacity=? where school_id=? and course_id=? and class_id=?",capacity,actor.schoolId(),course,classId)==0) db.update("insert into portal_group_policy(school_id,course_id,class_id,capacity) values(?,?,?,?)",actor.schoolId(),course,classId,capacity);
        if(((Number)data.get("revision")).longValue()>0) store(actor.schoolId(),data);return policy(actor.schoolId(),course,classId);
    }
    private boolean visible(Actor actor,Map<String,Object> group) {try {requireScope(actor,string(group,"courseId"),string(group,"classId"));return true;}catch(ResponseStatusException ignored) {return false;}}
    private double average(Map<String,Object> group,List<Map<String,Object>> results) {return GamificationValidator.ids(group).stream().mapToDouble(id->StudentRankingController.studentGrade(results,id,string(group,"courseId"),string(group,"classId"))).average().orElse(0);}
    public List<Map<String,Object>> list(Actor actor) {
        long own=studentId(actor);var results=items(documents.full(actor.schoolId(),"learning"),"results");var all=items(documents.full(actor.schoolId(),"gamification"),"groups").stream().filter(g->visible(actor,g)).sorted(Comparator.<Map<String,Object>>comparingInt(g->GamificationValidator.ids(g).size()>=2?0:1).thenComparingDouble(g->-average(g,results)).thenComparing(g->string(g,"id"))).toList();
        Map<String,Integer> ranks=new HashMap<>();List<Map<String,Object>> safe=new ArrayList<>();
        for(var group:all) {int size=GamificationValidator.ids(group).size();String scope=string(group,"courseId")+"/"+string(group,"classId");int rank=size<2?0:ranks.merge(scope,1,Integer::sum);Map<String,Object> row=new LinkedHashMap<>();for(String key:List.of("id","name","courseId","classId")) row.put(key,group.get(key));row.put("capacity",policy(actor.schoolId(),string(group,"courseId"),string(group,"classId")).get("capacity"));row.put("minimumMembers",2);row.put("memberCount",size);row.put("own",GamificationValidator.ids(group).contains(own));row.put("status",size<2?"forming":"active");row.put("rank",rank);
            // O elo indica posição relativa; nenhuma média ou nota de colegas é publicada.
            row.put("league",rank==0?"unranked":rank==1?"diamond":rank<=3?"gold":rank<=6?"silver":"bronze");safe.add(row);}
        return safe;
    }
    private Map<String,Object> safe(Actor actor,String id) {return list(actor).stream().filter(g->id.equals(g.get("id"))).findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));}
    private Map<String,Object> find(Actor actor,Map<String,Object> data,String id) {var group=items(data,"groups").stream().filter(g->id.equals(g.get("id"))).findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));requireScope(actor,string(group,"courseId"),string(group,"classId"));return group;}
    private String name(String value) {String name=value.trim();if(name.length()<2 || name.length()>60) bad("O nome deve ter de 2 a 60 caracteres.");return name;}
    private void unassigned(Map<String,Object> data,long own,String course,String classId) {if(items(data,"groups").stream().anyMatch(g->course.equals(g.get("courseId")) && classId.equals(g.get("classId")) && GamificationValidator.ids(g).contains(own))) throw new ResponseStatusException(HttpStatus.CONFLICT,"Saia do grupo atual antes de escolher outro nesta disciplina.");}
    @Transactional public Map<String,Object> create(Actor actor,Map<String,Object> input) {String course=string(input,"courseId"),classId=string(input,"classId"),name=name(string(input,"name"));requireScope(actor,course,classId);long own=studentId(actor);lock(actor.schoolId());var data=documents.full(actor.schoolId(),"gamification");unassigned(data,own,course,classId);String id=UUID.randomUUID().toString();var entries=new ArrayList<>(items(data,"groups"));entries.add(new LinkedHashMap<>(Map.of("id",id,"name",name,"courseId",course,"classId",classId,"capacity",policy(actor.schoolId(),course,classId).get("capacity"),"studentIds",List.of(own))));data.put("groups",entries);store(actor.schoolId(),data);return safe(actor,id);}
    @Transactional public Map<String,Object> join(Actor actor,String id) {long own=studentId(actor);lock(actor.schoolId());var data=documents.full(actor.schoolId(),"gamification");var group=find(actor,data,id);var members=new ArrayList<>(GamificationValidator.ids(group));if(members.contains(own)) return safe(actor,id);unassigned(data,own,string(group,"courseId"),string(group,"classId"));int capacity=((Number)policy(actor.schoolId(),string(group,"courseId"),string(group,"classId")).get("capacity")).intValue();if(members.size()>=capacity) throw new ResponseStatusException(HttpStatus.CONFLICT,"O grupo está cheio.");members.add(own);group.put("studentIds",members);group.put("capacity",capacity);store(actor.schoolId(),data);return safe(actor,id);}
    @Transactional public Map<String,Object> leave(Actor actor,String id) {long own=studentId(actor);lock(actor.schoolId());var data=documents.full(actor.schoolId(),"gamification");var group=find(actor,data,id);var members=new ArrayList<>(GamificationValidator.ids(group));if(!members.remove(own)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);if(members.isEmpty()) data.put("groups",items(data,"groups").stream().filter(g->!id.equals(g.get("id"))).toList());else group.put("studentIds",members);store(actor.schoolId(),data);return Map.of("id",id,"left",true);}
    @Transactional public Map<String,Object> rename(Actor actor,String id,String input) {String name=name(input);long own=studentId(actor);lock(actor.schoolId());var data=documents.full(actor.schoolId(),"gamification");var group=find(actor,data,id);if(!GamificationValidator.ids(group).contains(own)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);group.put("name",name);store(actor.schoolId(),data);return safe(actor,id);}
    public Map<String,Object> ranking(Actor actor) {
        long own=studentId(actor);var visible=list(actor);var results=items(documents.full(actor.schoolId(),"learning"),"results");Set<String> scopes=new LinkedHashSet<>();for(var group:visible) scopes.add(string(group,"courseId")+"/"+string(group,"classId"));List<Map<String,Object>> rounds=new ArrayList<>();for(String scope:scopes) {var selected=visible.stream().filter(g->scope.equals(string(g,"courseId")+"/"+string(g,"classId"))).toList();var first=selected.get(0);double grade=StudentRankingController.studentGrade(results,own,string(first,"courseId"),string(first,"classId"));rounds.add(Map.of("id",scope,"title",TeachingController.COURSES.getOrDefault(string(first,"courseId"),string(first,"courseId")),"courseId",first.get("courseId"),"classId",first.get("classId"),"ownGrade",grade,"ownPoints",grade,"groups",selected));}
        var data=documents.full(actor.schoolId(),"gamification");Set<String> rewardIds=new HashSet<>();for(var award:items(data,"awards")) if(own==asId(award.get("studentId"))) rewardIds.add(string(award,"rewardId"));return Map.of("rounds",rounds,"rewards",items(data,"rewards").stream().filter(r->rewardIds.contains(string(r,"id"))).map(r->Map.of("id",r.get("id"),"name",r.get("name"),"icon",r.get("icon"))).toList(),"scoreBasis","A classificação considera a média acadêmica dos integrantes. Apenas a própria nota é exibida; grupos com menos de dois integrantes estão em formação.");
    }
}
