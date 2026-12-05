"""
AgroSense - Préparation du dataset agricole, entraînement et évaluation
d'un modèle Random Forest (Scikit-learn) pour prédire les besoins d'irrigation.
"""
import os
import joblib
import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import accuracy_score, classification_report
from sklearn.model_selection import train_test_split

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
ROOT_DIR = os.path.dirname(BASE_DIR)
DATA_PATH = os.path.join(ROOT_DIR, "data", "agricultural_dataset.csv")
MODEL_DIR = os.path.join(BASE_DIR, "model")
MODEL_PATH = os.path.join(MODEL_DIR, "irrigation_rf_model.joblib")


def generate_agricultural_dataset(n_samples: int = 1200, seed: int = 42) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    ferme_ids = rng.integers(1, 4, size=n_samples)
    temperature = np.round(rng.uniform(12.0, 42.0, size=n_samples), 2)
    humidite_sol = np.round(rng.uniform(10.0, 90.0, size=n_samples), 2)
    humidite_air = np.round(rng.uniform(20.0, 95.0, size=n_samples), 2)
    precipitations = np.round(
        np.where(rng.random(n_samples) < 0.72, 0.0, rng.uniform(0.5, 25.0, size=n_samples)),
        2,
    )

    # Règle agronomique réaliste avec bruit léger
    # Tomates (1) demandent un sol >= 38%, Pommes de terre (2) >= 42%, Blé (3) >= 32%
    seuils = np.where(ferme_ids == 1, 38.0, np.where(ferme_ids == 2, 42.0, 32.0))
    besoin_score = (seuils - humidite_sol) * 1.4 + (temperature - 25.0) * 0.6 - precipitations * 1.8 - (humidite_air - 50.0) * 0.15
    besoin_score += rng.normal(0.0, 2.0, size=n_samples)
    irrigation_requise = (besoin_score > 0).astype(int)

    df = pd.DataFrame({
        "ferme_id": ferme_ids,
        "temperature": temperature,
        "humidite_sol": humidite_sol,
        "humidite_air": humidite_air,
        "precipitations": precipitations,
        "irrigation_requise": irrigation_requise,
    })
    os.makedirs(os.path.dirname(DATA_PATH), exist_ok=True)
    df.to_csv(DATA_PATH, index=False)
    return df


def train_and_save():
    print("[ML] Génération et nettoyage du dataset agricole...")
    df = generate_agricultural_dataset()
    df = df.dropna().drop_duplicates()

    features = ["ferme_id", "temperature", "humidite_sol", "humidite_air", "precipitations"]
    X = df[features]
    y = df["irrigation_requise"]

    X_train, X_test, y_train, y_test = train_test_split(X, y, test_size=0.2, random_state=42, stratify=y)

    model = RandomForestClassifier(n_estimators=120, max_depth=8, random_state=42)
    model.fit(X_train, y_train)

    y_pred = model.predict(X_test)
    acc = accuracy_score(y_test, y_pred)
    print(f"[ML] Exactitude (Accuracy) sur le jeu de test : {acc:.4f}")
    print(classification_report(y_test, y_pred, target_names=["Pas d'irrigation", "Irrigation requise"]))

    os.makedirs(MODEL_DIR, exist_ok=True)
    joblib.dump(model, MODEL_PATH)
    print(f"[ML] Modèle sauvegardé dans : {MODEL_PATH}")


if __name__ == "__main__":
    train_and_save()
