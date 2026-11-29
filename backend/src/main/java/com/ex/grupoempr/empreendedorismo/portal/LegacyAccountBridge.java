package com.ex.grupoempr.empreendedorismo.portal;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Importa uma conta histórica somente após validar a senha; nunca sobrescreve uma conta do portal. */
@Service
public class LegacyAccountBridge {
    private final JdbcTemplate db;
    public LegacyAccountBridge(JdbcTemplate db) {this.db=db;}
    private boolean matches(String password,String stored) {return stored!=null && (stored.matches("[0-9]+:[^:]+:[^:]+")?PasswordHasher.matches(password,stored):MessageDigest.isEqual(password.getBytes(StandardCharsets.UTF_8),stored.getBytes(StandardCharsets.UTF_8)));}
    public void importIfValid(String email,String password) {
        List<Map<String,Object>> candidates=new ArrayList<>();
        for(String table:List.of("professor","aluno")) for(var row:db.queryForList("select id,nome,email,senha,escola_id,school_id from "+table+" where lower(email)=?",email)) if(matches(password,(String)row.get("senha"))) {row.put("kind",table);candidates.add(row);}
        var parents=db.queryForList("select id,nome,email,senha,school_id from pais where lower(email)=?",email);
        for(var parent:parents) if(matches(password,(String)parent.get("senha"))) {
            var schools=db.queryForList("select distinct escola_id from aluno where pais_id=? and escola_id is not null",Long.class,parent.get("id"));
            if(schools.size()!=1) throw new ResponseStatusException(HttpStatus.CONFLICT,"O responsável precisa de vínculo inequívoco com uma escola.");parent.put("escola_id",schools.get(0));parent.put("kind","pais");candidates.add(parent);
        }
        if(candidates.isEmpty()) return;
        if(candidates.size()!=1) throw new ResponseStatusException(HttpStatus.CONFLICT,"Há cadastros históricos duplicados. Solicite a revisão da escola.");
        var old=candidates.get(0);String kind=(String)old.get("kind"),role=kind.equals("professor")?"teacher":kind.equals("aluno")?"student":"parent";
        if(!(old.get("escola_id") instanceof Number legacySchool)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Conta sem escola associada. Solicite a vinculação à equipe escolar.");
        String schoolName=db.queryForObject("select nome from escola where id=? for update",String.class,legacySchool.longValue());
        String school=old.get("school_id") instanceof String current && !current.isBlank()?current:UUID.nameUUIDFromBytes(("enigma-legacy-school:"+legacySchool.longValue()).getBytes(StandardCharsets.UTF_8)).toString();
        if(db.queryForObject("select count(*) from portal_school where id=?",Integer.class,school)==0) db.update("insert into portal_school(id,name,accent,logo) values(?,?,?,?)",school,schoolName.substring(0,Math.min(200,schoolName.length())),"#7c3aed","");
        // A mesma escola histórica recebe o mesmo vínculo, sem mover alunos já vinculados a outro portal.
        db.update("update aluno set school_id=? where escola_id=? and school_id is null",school,legacySchool.longValue());
        if(db.queryForObject("select count(*) from portal_member where email=?",Integer.class,email)>0) return;
        String member=UUID.nameUUIDFromBytes(("enigma-legacy-member:"+kind+":"+old.get("id")).getBytes(StandardCharsets.UTF_8)).toString();
        String courses=role.equals("teacher")?"matematica,portugues,ciencias,historia,geografia,fisica,quimica,biologia":"";
        db.update("insert into portal_member(id,school_id,name,email,role,password_hash,course_ids,class_ids) values(?,?,?,?,?,?,?,?)",member,school,old.get("nome"),email,role,PasswordHasher.hash(password),courses,"");
        db.update("update "+kind+" set school_id=? where id=? and school_id is null",school,old.get("id"));
        if(role.equals("student")) db.update("insert into portal_member_student(member_id,student_id) values(?,?)",member,old.get("id"));
        if(role.equals("parent")) for(Long student:db.queryForList("select id from aluno where pais_id=? and escola_id=?",Long.class,old.get("id"),legacySchool.longValue())) {db.update("update aluno set school_id=? where id=? and school_id is null",school,student);db.update("insert into portal_member_student(member_id,student_id) values(?,?)",member,student);}
    }
}
