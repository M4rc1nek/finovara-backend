pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        timeout(time: 60, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '10'))
    }

    environment {
        KUBECONFIG = '/var/jenkins_home/.kube/config'
    }

    stages {
        stage('Build and Test') {
            steps {
                sh 'mvn -B -ntp clean verify'
            }
        }

        stage('Docker Images') {
            when { branch 'main' }
            steps {
                sh '''
                    set -e
                    TAG=$(git rev-parse --short HEAD)

                    # module-folder:image-name (same names as in k8s/)
                    for pair in \
                        api-gateway:finovara-gateway \
                        auth-backend:finovara-auth-app \
                        finance-backend:finovara-finance-app \
                        activity-log-backend:finovara-activity-app \
                        notification-backend:finovara-notification-app \
                        report-backend:finovara-report-app \
                        security-monitoring-backend:finovara-security-monitoring-app
                    do
                        docker build -t "${pair##*:}:$TAG" "${pair%%:*}"
                    done
                '''
            }
        }

        stage('Load Images into Cluster') {
            when { branch 'main' }
            steps {
                sh '''
                    set -e
                    TAG=$(git rev-parse --short HEAD)
                    for img in finovara-gateway finovara-auth-app finovara-finance-app \
                               finovara-activity-app finovara-notification-app \
                               finovara-report-app finovara-security-monitoring-app
                    do
                        docker save "$img:$TAG" | docker exec -i desktop-control-plane ctr -n k8s.io images import -
                    done
                '''
            }
        }

        stage('Deploy DEV') {
            when { branch 'main' }
            steps {
                sh '''
                    set -e
                    TAG=$(git rev-parse --short HEAD)
                    NS=finovara
                    DEPLOYMENTS="finovara-gateway finovara-auth-app finovara-finance-app finovara-activity-app finovara-notification-app finovara-report-app finovara-security-monitoring-app"

                    # pin image tags in the workspace copy of the overlay (repo is not changed)
                    echo "images:" >> k8s/overlays/dev/kustomization.yaml
                    for d in $DEPLOYMENTS; do
                        printf "  - name: %s\\n    newTag: %s\\n" "$d" "$TAG" >> k8s/overlays/dev/kustomization.yaml
                    done

                    kubectl apply -k k8s/overlays/dev

                    # wait until every app is ready; roll back if not (this is also the smoke test)
                    for d in $DEPLOYMENTS; do
                        if ! kubectl rollout status deployment/$d -n $NS --timeout=300s; then
                            echo "DEV deploy failed, rolling back"
                            for r in $DEPLOYMENTS; do kubectl rollout undo deployment/$r -n $NS || true; done
                            exit 1
                        fi
                    done
                '''
            }
        }

        stage('Approve PROD') {
            when { branch 'main' }
            steps {
                timeout(time: 20, unit: 'MINUTES') {
                    input message: 'Deploy this version to PROD?', ok: 'Deploy'
                }
            }
        }

        stage('Deploy PROD') {
            when { branch 'main' }
            steps {
                sh '''
                    set -e
                    TAG=$(git rev-parse --short HEAD)
                    NS=finovara-prod
                    DEPLOYMENTS="finovara-gateway finovara-auth-app finovara-finance-app finovara-activity-app finovara-notification-app finovara-report-app finovara-security-monitoring-app"

                    echo "images:" >> k8s/overlays/prod/kustomization.yaml
                    for d in $DEPLOYMENTS; do
                        printf "  - name: %s\\n    newTag: %s\\n" "$d" "$TAG" >> k8s/overlays/prod/kustomization.yaml
                    done

                    kubectl apply -k k8s/overlays/prod

                    for d in $DEPLOYMENTS; do
                        if ! kubectl rollout status deployment/$d -n $NS --timeout=300s; then
                            echo "PROD deploy failed, rolling back"
                            for r in $DEPLOYMENTS; do kubectl rollout undo deployment/$r -n $NS || true; done
                            exit 1
                        fi
                    done
                '''
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true,
                  testResults: '**/target/surefire-reports/*.xml, **/target/failsafe-reports/*.xml'
        }
        success {
            archiveArtifacts artifacts: '*/target/*.jar', fingerprint: true
        }
    }
}
