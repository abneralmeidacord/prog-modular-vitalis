package br.com.vitalis.controller;

import java.time.LocalDate;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.vitalis.model.IndicadoresGerenciais;
import br.com.vitalis.service.IndicadoresService;

@RestController
@RequestMapping("/indicadores")
public class IndicadoresController {
    private final IndicadoresService service;

    public IndicadoresController(IndicadoresService service) {
        this.service = service;
    }

    @GetMapping
    public IndicadoresGerenciais obter(
            @RequestParam LocalDate inicio,
            @RequestParam LocalDate fim) {
        return service.calcular(inicio, fim);
    }
}
