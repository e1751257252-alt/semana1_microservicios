# Sistema de Gestión de Biblioteca Digital - Microservicios

Actividad de la semana 1 de Microservicios. Se replica la arquitectura vista en clase
(API Gateway + 3 microservicios + Redis + Docker Compose) para una biblioteca digital.

## Arquitectura

```
Cliente --> Gateway NGINX (8080) --> svc-catalogo  (8091) --+
                                 --> svc-prestamos (8092) --+--> Redis (6379)
                                 --> svc-miembros  (8093) --+
```

- Cada microservicio es independiente, no se llaman entre ellos.
- La "base de datos" de cada servicio es un mapa en memoria con un retardo de 80 ms
  para simular una consulta real.
- Los GET por id usan el patrón cache-aside: primero se busca en Redis, si no está
  se consulta la BD y se guarda en Redis con su TTL.

| Servicio      | Puerto | TTL cache |
|---------------|--------|-----------|
| svc-catalogo  | 8091   | 60 s      |
| svc-prestamos | 8092   | 60 s      |
| svc-miembros  | 8093   | 120 s     |

## Tecnologías

Java 17, Spring Boot 3, Maven, Spring Data Redis, Redis 7, NGINX, Docker Compose.

## Cómo levantar el proyecto

Solo se necesita Docker Desktop (el build de Maven se hace dentro del Dockerfile).

```bash
docker compose up -d --build
docker compose ps
```

Para bajar todo:

```bash
docker compose down
```

## Endpoints (a través del gateway, puerto 8080)

### svc-catalogo
| Método | Ruta | Descripción |
|--------|------|-------------|
| GET  | /libros/{isbn} | Consulta un libro (con caché) |
| POST | /libros | Registra un libro |
| GET  | /catalogo/health | Estado del servicio |

### svc-prestamos
| Método | Ruta | Descripción |
|--------|------|-------------|
| POST | /prestamos | Registra un préstamo |
| GET  | /prestamos/{id} | Consulta un préstamo (con caché) |
| PUT  | /prestamos/{id}/devolver | Marca el préstamo como devuelto |
| GET  | /prestamos/health | Estado del servicio |

### svc-miembros
| Método | Ruta | Descripción |
|--------|------|-------------|
| GET  | /miembros/{id} | Consulta un miembro (con caché) |
| POST | /miembros | Registra un miembro |
| GET  | /miembros/health | Estado del servicio |

## Datos de prueba precargados

- Libros: `978-3-16-148410-0`, `978-0-14-303943-3`, `978-84-376-0494-7`, `978-9978-67-142-5`
- Préstamos: `PRE-1001` (activo), `PRE-1002` (atrasado)
- Miembros: `M001`, `M002`, `M003`

## Pruebas

```bash
# 1ra vez -> BASE DE DATOS (~80 ms)
curl http://localhost:8080/libros/978-3-16-148410-0
# 2da vez -> CACHE Redis (~2 ms)
curl http://localhost:8080/libros/978-3-16-148410-0

curl http://localhost:8080/prestamos/PRE-1001
curl http://localhost:8080/miembros/M001

# crear registros
curl -X POST http://localhost:8080/libros -H "Content-Type: application/json" \
  -d '{"isbn":"978-0-307-47472-8","titulo":"La ciudad y los perros","autor":"Mario Vargas Llosa","genero":"Novela","anioPublicacion":1963,"copiasTotales":3,"copiasDisponibles":3}'

curl -X POST http://localhost:8080/miembros -H "Content-Type: application/json" \
  -d '{"nombre":"Pedro Salazar","email":"pedro.salazar@uisrael.edu.ec","tipoMiembro":"ESTUDIANTE"}'

curl -X POST http://localhost:8080/prestamos -H "Content-Type: application/json" \
  -d '{"isbn":"978-3-16-148410-0","miembroId":"M001"}'

curl -X PUT http://localhost:8080/prestamos/PRE-1001/devolver
```

Ejemplo de respuesta con caché:

```json
{
  "fuente": "CACHE Redis",
  "tiempoMs": 2,
  "data": {
    "isbn": "978-3-16-148410-0",
    "titulo": "Cien Años de Soledad",
    "autor": "Gabriel García Márquez",
    "genero": "Realismo mágico",
    "anioPublicacion": 1967,
    "disponible": true,
    "copiasTotales": 5,
    "copiasDisponibles": 3
  }
}
```

Para revisar las claves guardadas en Redis y su TTL:

```bash
docker exec -it redis redis-cli keys "*"
docker exec -it redis redis-cli ttl libro:978-3-16-148410-0
```

Existe también un archivo `pruebas.http` con todas las peticiones para usar con la
extensión REST Client de VS Code.
