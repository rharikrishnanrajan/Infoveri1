pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    environment {
        IMAGE_REPO = 'infoveri/dms-backend'
        IMAGE_TAG  = "${env.BUILD_NUMBER}"
        K8S_NS     = 'webapps'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build & Verify') {
            steps {
                dir('dms-backend') {
                    sh 'chmod +x mvnw && ./mvnw -B clean verify'
                }
            }
        }

        stage('SonarQube Analysis') {
            steps {
                dir('dms-backend') {
                    withSonarQubeEnv('SonarQube') {
                        sh './mvnw -B sonar:sonar'
                    }
                }
            }
        }

        stage('Docker Build') {
            steps {
                dir('dms-backend') {
                    sh "docker build -t ${IMAGE_REPO}:${IMAGE_TAG} ."
                }
            }
        }

        stage('Trivy Image Scan') {
            steps {
                sh "trivy image --exit-code 1 --severity HIGH,CRITICAL --no-progress ${IMAGE_REPO}:${IMAGE_TAG}"
            }
        }

        stage('Docker Push') {
            steps {
                withCredentials([usernamePassword(credentialsId: 'docker-registry-creds', usernameVariable: 'REG_USER', passwordVariable: 'REG_PASS')]) {
                    sh '''
                        echo "$REG_PASS" | docker login -u "$REG_USER" --password-stdin
                        docker push ${IMAGE_REPO}:${IMAGE_TAG}
                    '''
                }
            }
        }

        stage('Deploy to EKS') {
            steps {
                withCredentials([file(credentialsId: 'eks-kubeconfig', variable: 'KUBECONFIG')]) {
                    dir('dms-backend') {
                        sh """
                            kubectl apply -f k8s/configmap.yaml
                            kubectl apply -f k8s/service.yaml
                            kubectl apply -f k8s/deployment.yaml
                            kubectl apply -f k8s/hpa.yaml
                            kubectl -n ${K8S_NS} set image deployment/infoveri-backend infoveri-backend=${IMAGE_REPO}:${IMAGE_TAG}
                            kubectl -n ${K8S_NS} rollout status deployment/infoveri-backend --timeout=180s
                        """
                    }
                }
            }
        }
    }

    post {
        success {
            slackSend(color: 'good', message: "SUCCESS: ${env.JOB_NAME} #${env.BUILD_NUMBER} deployed ${IMAGE_REPO}:${IMAGE_TAG}")
        }
        failure {
            slackSend(color: 'danger', message: "FAILURE: ${env.JOB_NAME} #${env.BUILD_NUMBER} (${env.BUILD_URL})")
        }
    }
}
