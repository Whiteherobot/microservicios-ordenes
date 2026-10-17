from fastapi import FastAPI
from pydantic import BaseModel, Field

app = FastAPI(title="Shipping Calculator Service")

TARIFA_BASE = 5.0      # USD por envío
POR_KG = 0.5           # USD por kg
POR_KM = 0.2           # USD por km


class ShippingRequest(BaseModel):
    weight: float = Field(gt=0, le=1000, description="Peso total en kg")
    distance: float = Field(gt=0, le=5000, description="Distancia en km")


class ShippingResponse(BaseModel):
    cost: float


def costo_envio(peso_kg: float, distancia_km: float) -> float:
    """Tarifa base más un monto por kg y por km, redondeado a centavos."""
    return round(TARIFA_BASE + peso_kg * POR_KG + distancia_km * POR_KM, 2)


@app.post("/shipping/calculate", response_model=ShippingResponse)
def calculate_shipping(request: ShippingRequest):
    return ShippingResponse(cost=costo_envio(request.weight, request.distance))


@app.get("/health")
def health():
    return {"status": "UP"}
