package com.ex.grupoempr.empreendedorismo.controller;
import com.ex.grupoempr.empreendedorismo.portal.PortalController;
import com.ex.grupoempr.empreendedorismo.portal.PortalAuthService;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.List;
/** Mantém a rota histórica usando o cadastro e a autorização do portal. */
@RestController @RequestMapping("/professores")
public class ProfessorController {
    private final PortalController portal;
    public ProfessorController(PortalController portal) {this.portal=portal;}
    @GetMapping public List<PortalAuthService.Actor> list(@RequestHeader(value="Authorization",required=false) String token) {return portal.members(token);}
    @PostMapping public PortalAuthService.Actor create(@RequestHeader(value="Authorization",required=false) String token,@Valid @RequestBody PortalController.MemberInput input) {return portal.createMember(token,input);}
}
