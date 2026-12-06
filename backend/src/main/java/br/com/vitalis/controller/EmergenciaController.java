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
import br.com.vitalis.model.InicioAtendimento;
import br.com.vitalis.model.ObservacaoAtendimento;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.service.EmergenciaService;

@RestController
@RequestMapping("/emergencias")
@CrossOrigin(origins = "http://localhost:3000")
public class EmergenciaController {
    private final EmergenciaService service;

    public EmergenciaController(EmergenciaService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AtendimentoEmergencial> registrar(@RequestBody CadastroEmergencia cadastro) {
        AtendimentoEmergencial emergencia = service.registrar(cadastro);
        return ResponseEntity.created(URI.create("/emergencias/" + emergencia.getId())).body(emergencia);
    }

    @GetMapping
    public List<AtendimentoEmergencial> listar(@RequestParam(name = "pacienteId", required = false) Long pacienteId,
                                               @RequestParam(name = "status", required = false) StatusAtendimento status) {
        return service.listar(pacienteId, status);
    }

    @GetMapping("/{id}")
    public AtendimentoEmergencial buscar(@PathVariable("id") long id) {
        return service.buscar(id);
    }

    @PatchMapping("/{id}/iniciar")
    public AtendimentoEmergencial iniciar(@PathVariable("id") long id,
                                          @RequestBody(required = false) InicioAtendimento inicio) {
        return service.iniciar(id, inicio);
    }

    @PatchMapping("/{id}/concluir")
    public AtendimentoEmergencial concluir(@PathVariable("id") long id) {
        return service.concluir(id);
    }

    @PostMapping("/{id}/observacoes")
    public AtendimentoEmergencial registrarObservacao(@PathVariable("id") long id,
                                                      @RequestBody ObservacaoAtendimento observacao) {
        return service.registrarObservacao(id, observacao);
    }
}
