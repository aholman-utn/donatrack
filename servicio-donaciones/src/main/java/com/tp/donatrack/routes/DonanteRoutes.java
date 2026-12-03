package com.tp.donatrack.routes;

public class DonanteRoutes {
        private DonanteRoutes() {}

        public static final String BASE             = "/donantes";
        public static final String POR_ID              = "/{id}";
        public static final String POR_EMAIL           = "/{email}";
        public static final String HUMANO           = "/humano";
        public static final String JURIDICO         = "/juridico";
        public static final String ACTUALIZAR_HUMANO  = "/{id}/humano";
        public static final String ACTUALIZAR_JURIDICO = "/{id}/juridico";

}
