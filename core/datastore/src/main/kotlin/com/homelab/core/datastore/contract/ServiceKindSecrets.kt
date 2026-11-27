package com.homelab.core.datastore.contract

import com.homelab.core.model.ServiceKind

/** Secret field owned by a service. */
internal fun ServiceKind.secretKey(): SecretKey = when (this) {
    ServiceKind.LITELLM -> SecretKey.LITELLM_API_KEY
    ServiceKind.ADGUARD_HOME -> SecretKey.ADGUARD_PASSWORD
}
