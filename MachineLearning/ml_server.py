"""
AgroSense - Serveur TCP Python exposant le modèle Random Forest pour la prédiction
des besoins d'irrigation au serveur central Java.
Protocole : une ligne JSON en entrée -> une ligne JSON en sortie.
"""
import json
import os
import socket
import threading
from datetime import datetime
import joblib
import pandas as pd

HOST = "127.0.0.1"
PORT = 5050

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
MODEL_PATH = os.path.join(BASE_DIR, "model", "irrigation_rf_model.joblib")
FEATURES = ["ferme_id", "temperature", "humidite_sol", "humidite_air", "precipitations"]


def load_model():
    if not os.path.exists(MODEL_PATH):
        from train_model import train_and_save
        train_and_save()
    return joblib.load(MODEL_PATH)


MODEL = load_model()


def handle_client(conn: socket.socket, addr):
    try:
        with conn:
            data = conn.recv(4096)
            if not data:
                return
            req = json.loads(data.decode("utf-8").strip())
            ferme_id = int(req["fermeId"])
            temp = float(req["temperature"])
            hum_sol = float(req["humiditeSol"])
            hum_air = float(req["humiditeAir"])
            precip = float(req["precipitations"])

            df = pd.DataFrame([[ferme_id, temp, hum_sol, hum_air, precip]], columns=FEATURES)
            proba = float(MODEL.predict_proba(df)[0][1])
            requise = bool(proba >= 0.50)

            if requise:
                recommandation = f"Irrigation recommandée (confiance {proba * 100:.1f}%). Sol à {hum_sol:.1f}% et T={temp:.1f}°C."
            else:
                recommandation = f"Pas d'irrigation nécessaire (confiance {(1 - proba) * 100:.1f}%). Humidité du sol satisfaisante ({hum_sol:.1f}%)."

            resp = {
                "fermeId": ferme_id,
                "irrigationRequise": requise,
                "probabilite": round(proba, 4),
                "recommandation": recommandation,
                "timestamp": datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
            }
            conn.sendall((json.dumps(resp, ensure_ascii=False) + "\n").encode("utf-8"))
    except Exception as exc:
        err = {"error": str(exc)}
        try:
            conn.sendall((json.dumps(err) + "\n").encode("utf-8"))
        except OSError:
            pass


def start_server():
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as srv:
        srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        srv.bind((HOST, PORT))
        srv.listen(8)
        print(f"[ML-TCP] Serveur de prédiction Random Forest prêt sur {HOST}:{PORT}")
        while True:
            conn, addr = srv.accept()
            t = threading.Thread(target=handle_client, args=(conn, addr), daemon=True)
            t.start()


if __name__ == "__main__":
    start_server()
