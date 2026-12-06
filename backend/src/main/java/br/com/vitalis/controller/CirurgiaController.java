package br.com.vitalis.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.vitalis.entity.ProcedimentoCirurgico;
import br.com.vitalis.model.CadastroCirurgia;
import br.com.vitalis.model.InicioAtendimento;
import br.com.vitalis.model.ObservacaoAtendimento;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.service.CirurgiaService;

@RestController
@RequestMapping("/cirurgias")
@CrossOrigin(origins = "http://localhost:3000")
public class CirurgiaController {
    private final CirurgiaService service;

    public CirurgiaController(CirurgiaService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ProcedimentoCirurgico> agendar(@RequestBody CadastroCirurgia cadastro) {
        ProcedimentoCirurgico cirurgia = service.agendar(cadastro);
        return ResponseEntity.created(URI.create("/cirurgias/" + cirurgia.getId())).body(cirurgia);
    }

    @GetMapping
    public List<ProcedimentoCirurgico> listar(@RequestParam(name = "pacienteId", required = false) Long pacienteId,
                                              @RequestParam(name = "status", required = false) StatusAtendimento status) {
        return service.listar(pacienteId, status);
    }

    @GetMapping("/{id}")
    public ProcedimentoCirurgico buscar(@PathVariable("id") long id) {
        return service.buscar(id);
    }

    @PatchMapping("/{id}/iniciar")
    public ProcedimentoCirurgico iniciar(@PathVariable("id") long id,
                                         @RequestBody(required = false) InicioAtendimento inicio) {
        return service.iniciar(id, inicio);
    }

    @PatchMapping("/{id}/concluir")
    public ProcedimentoCirurgico concluir(@PathVariable("id") long id) {
        return service.concluir(id);
    }

    @PatchMapping("/{id}/cancelar")
    public ProcedimentoCirurgico cancelar(@PathVariable("id") long id) {
        return service.cancelar(id);
    }

    @PutMapping("/{id}/observacoes-pre-operatorias")
    public ProcedimentoCirurgico registrarObservacoesPreOperatorias(@PathVariable("id") long id,
                                                                   @RequestBody ObservacaoAtendimento observacao) {
        return service.registrarObservacoesPreOperatorias(id, observacao);
    }

    @PutMapping("/{id}/observacoes-pos-operatorias")
    public ProcedimentoCirurgico registrarObservacoesPosOperatorias(@PathVariable("id") long id,
                                                                   @RequestBody ObservacaoAtendimento observacao) {
        return service.registrarObservacoesPosOperatorias(id, observacao);
    }
}
