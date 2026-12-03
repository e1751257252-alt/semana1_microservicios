package com.biblioteca.miembros.controller;

import com.biblioteca.miembros.model.Miembro;
import com.biblioteca.miembros.model.Respuesta;
import com.biblioteca.miembros.service.MiembroService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/miembros")
public class MiembroController {

    private final MiembroService miembroService;

    public MiembroController(MiembroService miembroService) {
        this.miembroService = miembroService;
    }

    @PostMapping
    public ResponseEntity<?> crear(@RequestBody Miembro miembro) {
        if (miembro.getNombre() == null || miembro.getNombre().isBlank()
                || miembro.getEmail() == null || miembro.getEmail().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "nombre y email son obligatorios"));
        }
        if (miembro.getTipoMiembro() == null
                || !MiembroService.TIPOS.contains(miembro.getTipoMiembro().toUpperCase())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "tipoMiembro debe ser ESTUDIANTE, DOCENTE o EXTERNO"));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(miembroService.crear(miembro));
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("servicio", "svc-miembros", "estado", "UP");
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> obtener(@PathVariable String id) {
        Respuesta<Miembro> respuesta = miembroService.buscarPorId(id);
        if (respuesta == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "No existe el miembro " + id));
        }
        return ResponseEntity.ok(respuesta);
    }
}
