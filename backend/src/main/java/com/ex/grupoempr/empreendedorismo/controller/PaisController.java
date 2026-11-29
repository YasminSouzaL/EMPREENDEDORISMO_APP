package com.ex.grupoempr.empreendedorismo.controller;
import com.ex.grupoempr.empreendedorismo.portal.PortalController;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.*;
/** O cadastro de responsáveis usa os vínculos escolares persistidos do portal. */
@RestController @RequestMapping("/pais")
public class PaisController {
    private final PortalController portal;
    public PaisController(PortalController portal) {this.portal=portal;}
    @GetMapping public List<Map<String,Object>> list(@RequestHeader(value="Authorization",required=false) String token) {return portal.guardians(token);}
    @PostMapping public Map<String,Object> create(@RequestHeader(value="Authorization",required=false) String token,@Valid @RequestBody PortalController.GuardianInput input) {return portal.createGuardian(token,input);}
}
