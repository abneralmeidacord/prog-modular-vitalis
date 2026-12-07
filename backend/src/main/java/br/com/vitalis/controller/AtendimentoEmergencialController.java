package br.com.vitalis.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.model.CadastroEmergencia;
import br.com.vitalis.model.ObservacaoAtendimento;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.service.AtendimentoEmergencialService;

@RestController
@RequestMapping("/emergencias")
@CrossOrigin(origins = "http://localhost:3000")
public class AtendimentoEmergencialController {
    private final AtendimentoEmergencialService service;

    public AtendimentoEmergencialController(AtendimentoEmergencialService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AtendimentoEmergencial> cadastrar(@RequestBody CadastroEmergencia cadastro) {
        AtendimentoEmergencial atendimento = service.cadastrar(cadastro);
        return ResponseEntity.created(URI.create("/emergencias/" + atendimento.getId())).body(atendimento);
    }

    @GetMapping
    public List<AtendimentoEmergencial> listar(
            @RequestParam(required = false) PrioridadeEmergencia prioridade,
            @RequestParam(required = false) StatusAtendimento status,
            @RequestParam(required = false) Long pacienteId,
            @RequestParam(required = false) Long profissionalId) {
        return service.listar(prioridade, status, pacienteId, profissionalId);
    }

    @GetMapping("/{id}")
    public AtendimentoEmergencial buscar(@PathVariable long id) {
        return service.buscar(id);
    }

    @PatchMapping("/{id}/iniciar")
    public AtendimentoEmergencial iniciar(@PathVariable long id) {
        return service.iniciar(id);
    }

    @PatchMapping("/{id}/concluir")
    public AtendimentoEmergencial concluir(@PathVariable long id) {
        return service.concluir(id);
    }

    @PostMapping("/{id}/observacoes")
    public AtendimentoEmergencial registrarObservacao(@PathVariable long id,
                                                      @RequestBody ObservacaoAtendimento observacao) {
        return service.registrarObservacao(id, observacao);
    }
}
