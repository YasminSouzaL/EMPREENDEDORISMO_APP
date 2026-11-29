package com.ex.grupoempr.empreendedorismo.controller;
import com.ex.grupoempr.empreendedorismo.model.Ocorrencia;
import com.ex.grupoempr.empreendedorismo.repository.OcorrenciaRepository;
import com.ex.grupoempr.empreendedorismo.repository.AlunoRepository;
import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import java.util.*;
import static com.ex.grupoempr.empreendedorismo.learning.DocumentService.requireTeacher;
@RestController @RequestMapping("/ocorrencias")
public class OcorrenciaController {
    private final OcorrenciaRepository records;private final AlunoRepository students;private final PortalAuthService auth;
    public OcorrenciaController(OcorrenciaRepository records,AlunoRepository students,PortalAuthService auth) {this.records=records;this.students=students;this.auth=auth;}
    private Map<String,Object> safe(Ocorrencia row) {Map<String,Object> out=new LinkedHashMap<>();out.put("id",row.getId());out.put("descricao",row.getDescricao());out.put("data",row.getData());out.put("aluno",Map.of("id",row.getAluno().getId(),"nome",row.getAluno().getNome()));return out;}
    @GetMapping public List<Map<String,Object>> list(@RequestHeader(value="Authorization",required=false) String token) {var actor=auth.require(token);return records.findAll().stream().filter(row->actor.schoolId().equals(row.getSchoolId()) && auth.canReadStudent(actor,row.getAluno())).map(this::safe).toList();}
    @GetMapping("/aluno/{id}") public List<Map<String,Object>> byStudent(@RequestHeader(value="Authorization",required=false) String token,@PathVariable Long id) {return list(token).stream().filter(row->id.equals(((Map<?,?>)row.get("aluno")).get("id"))).toList();}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@RequestHeader(value="Authorization",required=false) String token,@Valid @RequestBody Ocorrencia row) {var actor=auth.require(token);requireTeacher(actor);if(row.getId()!=null || row.getAluno()==null || row.getAluno().getId()==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Informe o aluno, sem identificador de ocorrência.");var student=students.findById(row.getAluno().getId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));if(!auth.canReadStudent(actor,student)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);row.setAluno(student);row.setProfessor(null);row.setSchoolId(actor.schoolId());return safe(records.save(row));}
}
