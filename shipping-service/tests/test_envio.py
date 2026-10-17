import pytest
from fastapi.testclient import TestClient

from app.main import app, costo_envio

cliente = TestClient(app)


def test_tarifa():
    assert costo_envio(2, 10) == 8.0          # 5 + 1 + 2
    assert costo_envio(0.6, 12) == 7.7        # se redondea a centavos


def test_endpoint():
    r = cliente.post("/shipping/calculate", json={"weight": 2, "distance": 10})
    assert r.status_code == 200
    assert r.json() == {"cost": 8.0}


@pytest.mark.parametrize("cuerpo", [{"weight": 0, "distance": 10}, {"weight": 1, "distance": -5}, {"weight": 1}])
def test_rechaza_peso_o_distancia_invalidos(cuerpo):
    # Antes un peso o una distancia negativos daban un costo negativo.
    assert cliente.post("/shipping/calculate", json=cuerpo).status_code == 422


def test_health():
    assert cliente.get("/health").json() == {"status": "UP"}
