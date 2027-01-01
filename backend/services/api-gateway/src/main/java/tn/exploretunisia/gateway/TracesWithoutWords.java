package tn.exploretunisia.gateway;

import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import org.springframework.cloud.gateway.filter.headers.observation.DefaultGatewayObservationConvention;
import org.springframework.cloud.gateway.filter.headers.observation.GatewayContext;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/** What somebody searches for stands behind the question mark of an address. It stays out of the traces (ADR-0032). */
@Component
class TracesWithoutWords extends DefaultGatewayObservationConvention {

    @Override
    public KeyValues getHighCardinalityKeyValues(GatewayContext context) {
        String address = UriComponentsBuilder.fromUri(context.getRequest().getURI()).replaceQuery(null).fragment(null).build().toUriString();
        return super.getHighCardinalityKeyValues(context).and(KeyValue.of("http.uri", address));
    }
}
