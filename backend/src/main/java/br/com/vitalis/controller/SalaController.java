package br.com.vitalis.controller;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.vitalis.entity.ReservaSala;
import br.com.vitalis.entity.Sala;
import br.com.vitalis.model.CadastroSala;
import br.com.vitalis.service.SalaService;

@RestController
@RequestMapping("/salas")
@CrossOrigin(origins = "http://localhost:3000")
public class SalaController {
    private final SalaService service;

    public SalaController(SalaService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Sala> cadastrar(@RequestBody CadastroSala cadastro) {
        Sala sala = service.cadastrar(cadastro);
        return ResponseEntity.created(URI.create("/salas/" + sala.getId())).body(sala);
    }

    @GetMapping
    public List<Sala> listar() {
        return service.listar();
    }

    @GetMapping("/disponiveis")
    public List<Sala> listarDisponiveis(
            @RequestParam(name = "inicio") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @RequestParam(name = "fim") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fim) {
        return service.listarDisponiveis(inicio, fim);
    }

    @GetMapping("/{id}")
    public Sala buscar(@PathVariable("id") long id) {
        return service.buscar(id);
    }

    @GetMapping("/{id}/reservas")
    public List<ReservaSala> listarReservas(@PathVariable("id") long id,
                                           @RequestParam(name = "ativas", required = false) Boolean ativas) {
        return service.listarReservas(id, ativas);
    }
}
