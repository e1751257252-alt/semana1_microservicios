package com.biblioteca.prestamos.controller;

import com.biblioteca.prestamos.model.Prestamo;
import com.biblioteca.prestamos.model.Respuesta;
import com.biblioteca.prestamos.service.PrestamoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/prestamos")
public class PrestamoController {

    private final PrestamoService prestamoService;

    public PrestamoController(PrestamoService prestamoService) {
        this.prestamoService = prestamoService;
    }

    @PostMapping
    public ResponseEntity<?> crear(@RequestBody Prestamo prestamo) {
        if (prestamo.getIsbn() == null || prestamo.getIsbn().isBlank()
                || prestamo.getMiembroId() == null || prestamo.getMiembroId().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "isbn y miembroId son obligatorios"));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(prestamoService.crear(prestamo));
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("servicio", "svc-prestamos", "estado", "UP");
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> obtener(@PathVariable String id) {
        Respuesta<Prestamo> respuesta = prestamoService.buscarPorId(id);
        if (respuesta == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "No existe el prestamo " + id));
        }
        return ResponseEntity.ok(respuesta);
    }

    @PutMapping("/{id}/devolver")
    public ResponseEntity<?> devolver(@PathVariable String id) {
        Prestamo prestamo = prestamoService.devolver(id);
        if (prestamo == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "No existe el prestamo " + id));
        }
        return ResponseEntity.ok(prestamo);
    }
}
