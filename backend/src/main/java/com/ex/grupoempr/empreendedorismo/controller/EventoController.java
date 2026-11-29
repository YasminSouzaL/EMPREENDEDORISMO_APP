package com.ex.grupoempr.empreendedorismo.controller;
import com.ex.grupoempr.empreendedorismo.model.Evento;
import com.ex.grupoempr.empreendedorismo.repository.EventoRepository;
import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import java.util.*;
import static com.ex.grupoempr.empreendedorismo.learning.DocumentService.requireTeacher;
@RestController @RequestMapping("/eventos")
public class EventoController {
    private final EventoRepository events;private final PortalAuthService auth;
    public EventoController(EventoRepository events,PortalAuthService auth) {this.events=events;this.auth=auth;}
    private Map<String,Object> safe(Evento event) {Map<String,Object> out=new LinkedHashMap<>();out.put("id",event.getId());out.put("titulo",event.getTitulo());out.put("descricao",event.getDescricao());out.put("data",event.getData());return out;}
    @GetMapping public List<Map<String,Object>> list(@RequestHeader(value="Authorization",required=false) String token) {var actor=auth.require(token);auth.requireStaff(actor);return events.findAll().stream().filter(e->actor.schoolId().equals(e.getSchoolId())).map(this::safe).toList();}
    @GetMapping("/{id}") public Map<String,Object> get(@RequestHeader(value="Authorization",required=false) String token,@PathVariable Long id) {return list(token).stream().filter(e->id.equals(e.get("id"))).findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@RequestHeader(value="Authorization",required=false) String token,@Valid @RequestBody Evento event) {var actor=auth.require(token);requireTeacher(actor);if(event.getId()!=null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Não informe identificador no cadastro.");event.setSchoolId(actor.schoolId());event.setProfessor(null);return safe(events.save(event));}
}
