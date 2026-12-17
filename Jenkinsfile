pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        timeout(time: 30, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '10'))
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