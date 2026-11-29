def dockerTag = {
    def sha = sh(returnStdout: true, script: 'git rev-parse --short HEAD').trim()
    ["latest", sha]
}

pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        timestamps()
        timeout(time: 1, unit: 'HOURS')
    }

    environment {
        IMAGE               = 'thekhiem7/mentorx-api'
        REGISTRY_CREDENTIAL = 'thekhiem7-dockerhub-credentials'
        REGISTRY_URL        = 'https://index.docker.io/v1/'
    }

    stages {
        stage('Checkout') {
            steps { checkout scm }
        }

        stage('Build & Push') {
            when { branch 'main' }
            steps {
                script {
                    def tags = dockerTag()
                    def img = docker.build("${IMAGE}:${tags[0]}", ".")
                    docker.withRegistry(REGISTRY_URL, REGISTRY_CREDENTIAL) {
                        img.push(tags[0])
                        img.push(tags[1])
                    }
                }
            }
        }

        stage('Deploy') {
            when { branch 'main' }
            steps {
                catchError(buildResult: 'SUCCESS', stageResult: 'UNSTABLE') {
                    withCredentials([
                        string(credentialsId: 'portainer-mentorx-webhook', variable: 'PORTAINER_WEBHOOK')
                    ]) {
                        sh '''
                            set +e
                            for attempt in 1 2 3; do
                                RESPONSE_FILE="$(mktemp)"
                                HTTP_STATUS=$(curl -sS --connect-timeout 10 --max-time 60 -o "$RESPONSE_FILE" -w "%{http_code}" -X POST "$PORTAINER_WEBHOOK")
                                CURL_EXIT=$?
                                RESPONSE_BODY=$(head -c 1000 "$RESPONSE_FILE")
                                rm -f "$RESPONSE_FILE"

                                if [ "$CURL_EXIT" -eq 0 ] && { [ "$HTTP_STATUS" = "200" ] || [ "$HTTP_STATUS" = "201" ] || [ "$HTTP_STATUS" = "202" ] || [ "$HTTP_STATUS" = "204" ] || [ "$HTTP_STATUS" = "524" ]; }; then
                                    echo "Deployment triggered successfully (Status: $HTTP_STATUS)"
                                    exit 0
                                fi

                                echo "Deployment trigger failed (attempt $attempt/3, curl exit: $CURL_EXIT, status: ${HTTP_STATUS:-none})"
                                if [ -n "$RESPONSE_BODY" ]; then
                                    printf 'Portainer response: %s\\n' "$RESPONSE_BODY"
                                fi

                                if [ "$attempt" -lt 3 ]; then
                                    sleep $((attempt * 10))
                                fi
                            done

                            echo "Portainer webhook did not accept deployment after 3 attempts."
                            exit 1
                        '''
                    }
                }
            }
        }
    }

    post {
        always { cleanWs() }
    }
}
