package com.agrosense.udp;

import com.agrosense.common.model.MesureCapteur;

/**
 * Interface de rappel déclenchée à chaque mesure UDP validée.
 */
@FunctionalInterface
public interface MesureListener {
    void onMesureRecue(MesureCapteur mesure);
}
